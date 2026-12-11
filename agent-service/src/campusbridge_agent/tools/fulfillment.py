from enum import StrEnum
from typing import Any

from langchain.tools import ToolRuntime, tool
from langchain_core.tools import BaseTool
from langgraph.types import Command

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError, or_else, required
from campusbridge_agent.clients.generated.api.disputes import evidence, open_with_images
from campusbridge_agent.clients.generated.api.reviews import create_review
from campusbridge_agent.clients.generated.api.tasks import (
    confirm_completion,
    get_task_detail,
    list_task_fulfillments,
    reject_completion,
    submit_completion_with_images,
    withdraw_provider,
)
from campusbridge_agent.clients.generated.api.tasks import get_fulfillment_detail as detail_api
from campusbridge_agent.clients.generated.api.tasks import list_my_fulfillments as list_mine
from campusbridge_agent.clients.generated.models.completion_reason_request import (
    CompletionReasonRequest,
)
from campusbridge_agent.clients.generated.models.create_review_request import CreateReviewRequest
from campusbridge_agent.clients.generated.models.dispute_evidence_request import (
    DisputeEvidenceRequest,
)
from campusbridge_agent.clients.generated.models.fulfillment_detail_view import (
    FulfillmentDetailView,
)
from campusbridge_agent.clients.generated.models.list_my_fulfillments_role import (
    ListMyFulfillmentsRole,
)
from campusbridge_agent.clients.generated.models.list_my_fulfillments_status import (
    ListMyFulfillmentsStatus,
)
from campusbridge_agent.clients.generated.models.open_dispute_request import OpenDisputeRequest
from campusbridge_agent.clients.generated.models.submit_completion_request import (
    SubmitCompletionRequest,
)
from campusbridge_agent.clients.generated.models.task_reason_request import TaskReasonRequest
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.schemas import Page, PositiveId, Size
from campusbridge_agent.tools.common import (
    Preflight,
    PreparedWrite,
    clipped,
    confirm,
    project,
    tool_result,
)
from campusbridge_agent.tools.matching import task_projection

FULFILLMENT_FIELDS = (
    "id",
    "taskId",
    "requesterId",
    "requesterName",
    "providerId",
    "providerName",
    "status",
    "acceptedAt",
    "submittedAt",
    "closedAt",
    "updatedAt",
)
PROOF_FIELDS = ("id", "fulfillmentId", "status", "createdAt", "submittedAt", "rejectReason")


class CompletionAction(StrEnum):
    CONFIRM = "confirm"
    REJECT = "reject"


class DisputeMode(StrEnum):
    OPEN = "open"
    ADD_EVIDENCE = "add_evidence"


def limit_error(message: str) -> BusinessApiError:
    return BusinessApiError(AgentErrorCode.VALIDATION_FAILED, message)


def fulfillment_tools(business: BusinessApi) -> tuple[list[BaseTool], dict[str, Preflight]]:
    call = business.call

    async def detail(context: AgentRuntimeContext, fulfillment_id: int) -> FulfillmentDetailView:
        return await call(detail_api.asyncio_detailed, context, fulfillment_id=fulfillment_id)

    async def prepare_handle(
        context: AgentRuntimeContext, state: dict, args: dict
    ) -> PreparedWrite:
        if args["action"] == CompletionAction.CONFIRM:
            return PreparedWrite.from_args(
                "确认完成凭证", args, "确认后完成履约，线上托管积分结算给接单者。"
            )
        return PreparedWrite.from_args("驳回完成凭证", args, "驳回后回到履约中，接单者可补交凭证。")

    async def prepare_dispute(
        context: AgentRuntimeContext, state: dict, args: dict
    ) -> PreparedWrite:
        if args["mode"] == DisputeMode.OPEN:
            if not args.get("task_id"):
                raise limit_error("请指定任务编号")
            return PreparedWrite.from_args("发起履约争议", args, "发起争议后暂停自动确认与结算。")
        if not args.get("dispute_id"):
            raise limit_error("请指定争议编号")
        return PreparedWrite.from_args("补充争议举证", args, "补充说明将写入争议记录。")

    @tool
    async def list_my_fulfillments(
        runtime: ToolRuntime[AgentRuntimeContext],
        task_id: PositiveId | None = None,
        role: ListMyFulfillmentsRole | None = None,
        status: ListMyFulfillmentsStatus | None = None,
        page: Page = 1,
        size: Size = 10,
    ) -> dict[str, Any]:
        """按本人角色、履约状态或任务查询履约列表。"""
        context = runtime.context
        if task_id is not None:
            rows = await call(list_task_fulfillments.asyncio_detailed, context, task_id=task_id)
            filtered = [row for row in rows if status is None or row.status == status]
            start = (page - 1) * size
            items = [
                {"fulfillment": project(row, *FULFILLMENT_FIELDS), "task": {"id": task_id}}
                for row in filtered[start : start + size]
            ]
            meta = {
                "page": page,
                "size": size,
                "total": len(filtered),
                "hasMore": start + size < len(filtered),
            }
        else:
            response = await call(
                list_mine.asyncio_detailed,
                context,
                role=role or UNSET,
                status=status or UNSET,
                page=page,
                size=size,
            )
            items = [
                {
                    "fulfillment": project(item.fulfillment, *FULFILLMENT_FIELDS),
                    "task": required(item.task).to_dict(),
                }
                for item in or_else(response.items, [])[:size]
            ]
            meta = project(response, "page", "size", "total", "hasMore")
        return clipped({**meta, "items": items})

    @tool
    async def get_fulfillment_detail(
        fulfillment_id: PositiveId,
        runtime: ToolRuntime[AgentRuntimeContext],
        include_full_task: bool = False,
    ) -> dict[str, Any]:
        """查询一次履约的状态、交付记录、驳回说明及可访问的原生详情。"""
        data = await detail(runtime.context, fulfillment_id)
        fulfillment = required(data.fulfillment)
        task = required(data.task)
        task_data = task.to_dict()
        if include_full_task:
            task_data = task_projection(
                await call(
                    get_task_detail.asyncio_detailed, runtime.context, task_id=required(task.id)
                ),
            )
        return clipped(
            {
                "fulfillment": project(fulfillment, *FULFILLMENT_FIELDS),
                "task": task_data,
                "routeHintAvailable": bool(data.route_hint),
                "submissions": [
                    {
                        **project(item.proof, *PROOF_FIELDS),
                        "attachmentCount": len(or_else(item.attachments, [])),
                    }
                    for item in or_else(data.submissions, [])[:10]
                ],
                "dispute": project(data.dispute, "id", "status", "ruling"),
            }
        )

    @tool
    async def submit_completion_proof(
        task_id: PositiveId,
        description: str,
        runtime: ToolRuntime[AgentRuntimeContext],
    ) -> Command:
        """审批后提交纯文字完成凭证，带图请从原生页面上传。"""
        result = await call(
            submit_completion_with_images.asyncio_detailed,
            runtime.context,
            task_id=task_id,
            body=SubmitCompletionRequest(description=description),
        )
        return tool_result(runtime, project(result, *PROOF_FIELDS))

    @tool
    async def handle_completion_proof(
        task_id: PositiveId,
        action: CompletionAction,
        runtime: ToolRuntime[AgentRuntimeContext],
        reason: str | None = None,
    ) -> Command:
        """审批后确认完成或带说明驳回凭证。"""
        if action == CompletionAction.CONFIRM:
            await call(
                confirm_completion.asyncio_detailed, runtime.context, task_id=task_id, optional=True
            )
        else:
            await call(
                reject_completion.asyncio_detailed,
                runtime.context,
                task_id=task_id,
                body=CompletionReasonRequest(reason=reason or ""),
                optional=True,
            )
        return tool_result(runtime, {"taskId": task_id, "action": action})

    @tool
    async def withdraw_from_fulfillment(
        task_id: PositiveId,
        reason: str,
        runtime: ToolRuntime[AgentRuntimeContext],
    ) -> Command:
        """审批后退出本人当前履约，核对冷静期与信用扣分。"""
        result = await call(
            withdraw_provider.asyncio_detailed,
            runtime.context,
            task_id=task_id,
            body=TaskReasonRequest(reason=reason),
        )
        return tool_result(runtime, project(result, "id", "status", "title"))

    @tool
    async def manage_task_dispute(
        mode: DisputeMode,
        text: str,
        runtime: ToolRuntime[AgentRuntimeContext],
        task_id: PositiveId | None = None,
        dispute_id: PositiveId | None = None,
    ) -> Command:
        """审批后发起履约争议或补充文字举证。"""
        if mode == DisputeMode.OPEN:
            if task_id is None:
                raise limit_error("发起争议须指定任务")
            result = await call(
                open_with_images.asyncio_detailed,
                runtime.context,
                task_id=task_id,
                body=OpenDisputeRequest(reason=text),
            )
            data = project(result, "id", "taskId", "fulfillmentId", "status")
        else:
            if dispute_id is None:
                raise limit_error("补证须指定争议编号，说明最长 300 字")
            await call(
                evidence.asyncio_detailed,
                runtime.context,
                id=dispute_id,
                body=DisputeEvidenceRequest(note=text),
                optional=True,
            )
            data = {"id": dispute_id, "evidenceAdded": True}
        return tool_result(runtime, data)

    @tool
    async def submit_fulfillment_review(
        task_id: PositiveId,
        rating: int,
        runtime: ToolRuntime[AgentRuntimeContext],
        fulfillment_id: PositiveId | None = None,
        comment: str | None = None,
    ) -> Command:
        """审批后提交履约互评。1 至 2 星须填写评语。"""
        result = await call(
            create_review.asyncio_detailed,
            runtime.context,
            task_id=task_id,
            body=CreateReviewRequest(
                rating=rating, fulfillment_id=fulfillment_id or UNSET, comment=comment or UNSET
            ),
        )
        return tool_result(runtime, project(result, "id", "taskId", "fulfillmentId", "rating"))

    return [
        list_my_fulfillments,
        get_fulfillment_detail,
        submit_completion_proof,
        handle_completion_proof,
        withdraw_from_fulfillment,
        manage_task_dispute,
        submit_fulfillment_review,
    ], {
        "submit_completion_proof": confirm("提交完成凭证", "提交后由发布者确认或驳回。"),
        "handle_completion_proof": prepare_handle,
        "withdraw_from_fulfillment": confirm(
            "退出履约", "接单 5 分钟内退出不扣分，超时扣 6 信用分，以提交时为准。"
        ),
        "manage_task_dispute": prepare_dispute,
        "submit_fulfillment_review": confirm("提交履约评价", "评价提交后公开，无法修改或删除。"),
    }
