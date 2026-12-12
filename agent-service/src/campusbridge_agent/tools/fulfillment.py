import asyncio
from datetime import UTC, datetime, timedelta
from enum import StrEnum
from typing import Annotated, Any

from langchain.tools import ToolRuntime, tool
from langchain_core.tools import BaseTool
from langgraph.types import Command
from pydantic import Field, StringConstraints

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.auth.ephemeral import AuthorizedDeliveryHint, publish_delivery_hint
from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError, or_else, required
from campusbridge_agent.clients.generated.api.disputes import detail as dispute_detail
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
from campusbridge_agent.clients.generated.models.confirm_completion_request import (
    ConfirmCompletionRequest,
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
from campusbridge_agent.clients.generated.models.task_fulfillment_view import TaskFulfillmentView
from campusbridge_agent.clients.generated.models.task_fulfillment_view_status import (
    TaskFulfillmentViewStatus as FulfillmentStatus,
)
from campusbridge_agent.clients.generated.models.task_list_item_view import TaskListItemView
from campusbridge_agent.clients.generated.models.task_list_item_view_reward_type import (
    TaskListItemViewRewardType as RewardType,
)
from campusbridge_agent.clients.generated.models.task_reason_request import TaskReasonRequest
from campusbridge_agent.clients.generated.types import UNSET, Unset
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.memory.draft_sync import parse_timestamp
from campusbridge_agent.tools.common import (
    Preflight,
    PreparedWrite,
    Text300,
    clipped,
    project,
    tool_result,
)
from campusbridge_agent.tools.matching import task_projection
from campusbridge_agent.tools.tasks import Page, PositiveId, Size

Text500 = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=500)]
Text1000 = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=1000)]
Rating = Annotated[int, Field(ge=1, le=5, strict=True)]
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


def cooling_period_expired(fulfillment: TaskFulfillmentView) -> bool:
    return datetime.now(UTC) > parse_timestamp(required(fulfillment.accepted_at)) + timedelta(
        minutes=5
    )


def fulfillment_tools(business: BusinessApi) -> tuple[list[BaseTool], dict[str, Preflight]]:
    call = business.call

    async def detail(context: AgentRuntimeContext, fulfillment_id: int) -> FulfillmentDetailView:
        return await call(detail_api.asyncio_detailed, context, fulfillment_id=fulfillment_id)

    async def current(
        context: AgentRuntimeContext,
        task_id: int,
        expected: set[FulfillmentStatus],
        *,
        role: ListMyFulfillmentsRole | None = None,
    ) -> tuple[TaskListItemView, FulfillmentDetailView]:
        task = await call(get_task_detail.asyncio_detailed, context, task_id=task_id)
        if not task.current_fulfillment_id:
            raise BusinessApiError(AgentErrorCode.TASK_STATE_CONFLICT, "没有当前履约记录")
        data = await detail(context, task.current_fulfillment_id)
        fulfillment = required(data.fulfillment)
        match role:
            case ListMyFulfillmentsRole.REQUESTER:
                authorized = fulfillment.requester_id == context.user_id
            case ListMyFulfillmentsRole.PROVIDER:
                authorized = fulfillment.provider_id == context.user_id
            case None:
                authorized = context.user_id in {fulfillment.requester_id, fulfillment.provider_id}
        if not authorized:
            raise BusinessApiError(AgentErrorCode.ACCESS_DENIED, "当前用户无权处理该履约")
        if isinstance(fulfillment.status, Unset) or fulfillment.status not in expected:
            raise BusinessApiError(AgentErrorCode.TASK_STATE_CONFLICT, "履约当前状态不支持该操作")
        return task, data

    async def prepare_submit(
        context: AgentRuntimeContext, state: dict[str, Any], args: dict[str, Any]
    ) -> PreparedWrite:
        task, data = await current(
            context,
            args["task_id"],
            {FulfillmentStatus.IN_PROGRESS},
            role=ListMyFulfillmentsRole.PROVIDER,
        )
        fulfillment = required(data.fulfillment)
        return PreparedWrite(
            "提交完成凭证",
            args,
            {
                "taskId": required(task.id),
                "title": required(task.title),
                "fulfillmentId": required(fulfillment.id),
                "description": args["description"],
            },
            "提交后进入待确认，发布者可核对凭证并确认或驳回。",
        )

    async def prepare_handle(
        context: AgentRuntimeContext, state: dict[str, Any], args: dict[str, Any]
    ) -> PreparedWrite:
        task, data = await current(
            context,
            args["task_id"],
            {FulfillmentStatus.PENDING_CONFIRMATION},
            role=ListMyFulfillmentsRole.REQUESTER,
        )
        fulfillment_id = required(required(data.fulfillment).id)
        submissions = or_else(data.submissions, [])
        if not submissions:
            raise BusinessApiError(AgentErrorCode.TASK_STATE_CONFLICT, "未找到待验凭证，请重新查看履约")
        proof = required(submissions[0].proof)
        if proof.fulfillment_id != fulfillment_id or proof.rejected_at:
            raise BusinessApiError(AgentErrorCode.TASK_STATE_CONFLICT, "交付已变化，请重新查看履约")
        target = {"fulfillmentId": fulfillment_id, "proofId": required(proof.id)}
        confirm = args["action"] == CompletionAction.CONFIRM
        if not confirm and not args.get("reason"):
            raise limit_error("驳回完成凭证须填写原因")
        if confirm:
            notice = "确认后履约完成。"
            if task.reward_type == RewardType.ONLINE:
                notice += f"托管的 {required(task.reward_amount)} 积分结算给本次接单者。"
        else:
            notice = "驳回后回到履约中，接单者可补交凭证。"
        return PreparedWrite(
            "确认完成凭证" if confirm else "驳回完成凭证",
            {**args, **target},
            {
                "taskId": required(task.id),
                "title": required(task.title),
                **target,
                "submittedAt": proof.submitted_at.isoformat() if proof.submitted_at else None,
                "attachmentCount": len(or_else(submissions[0].attachments, [])),
                "reason": args.get("reason"),
            },
            notice,
        )

    async def prepare_withdraw(
        context: AgentRuntimeContext, state: dict[str, Any], args: dict[str, Any]
    ) -> PreparedWrite:
        task, data = await current(
            context,
            args["task_id"],
            {FulfillmentStatus.IN_PROGRESS},
            role=ListMyFulfillmentsRole.PROVIDER,
        )
        fulfillment = required(data.fulfillment)
        expired = cooling_period_expired(fulfillment)
        return PreparedWrite(
            "退出履约",
            {
                **args,
                "creditPenalty": 6 if expired else 0,
                "fulfillmentId": required(fulfillment.id),
            },
            {
                "taskId": required(task.id),
                "title": required(task.title),
                "fulfillmentId": required(fulfillment.id),
                "reason": args["reason"],
                "acceptedAt": required(fulfillment.accepted_at).isoformat(),
            },
            "已超过 5 分钟冷静期，退出将扣 6 信用分。"
            if expired
            else "仍在 5 分钟冷静期，退出暂不扣信用分。",
        )

    async def prepare_dispute(
        context: AgentRuntimeContext, state: dict[str, Any], args: dict[str, Any]
    ) -> PreparedWrite:
        if args["mode"] == DisputeMode.OPEN:
            if not args.get("task_id"):
                raise limit_error("发起争议须指定任务")
            task, data = await current(
                context,
                args["task_id"],
                {FulfillmentStatus.IN_PROGRESS, FulfillmentStatus.PENDING_CONFIRMATION},
            )
            fulfillment = required(data.fulfillment)
            return PreparedWrite(
                "发起履约争议",
                args,
                {
                    "taskId": required(task.id),
                    "fulfillmentId": required(fulfillment.id),
                    "reason": args["text"],
                },
                "发起争议后暂停自动确认与托管结算，双方可在裁决前补充举证。",
            )
        if not args.get("dispute_id") or len(args["text"]) > 300:
            raise limit_error("补证须指定争议编号，说明最长 300 字")
        target = await call(dispute_detail.asyncio_detailed, context, id=args["dispute_id"])
        dispute = required(target.dispute)
        if dispute.handled_at or dispute.ruling:
            raise BusinessApiError(AgentErrorCode.TASK_STATE_CONFLICT, "该争议已裁决")
        return PreparedWrite(
            "补充争议举证",
            args,
            {"disputeId": args["dispute_id"], "text": args["text"]},
            "补充说明会写入争议记录，供双方与管理员查阅。",
        )

    async def prepare_review(
        context: AgentRuntimeContext, state: dict[str, Any], args: dict[str, Any]
    ) -> PreparedWrite:
        if args["rating"] <= 2 and not args.get("comment"):
            raise limit_error("1 至 2 星评价须填写评语")
        if fulfillment_id := args.get("fulfillment_id"):
            data = await detail(context, fulfillment_id)
            target = required(data.fulfillment)
            if target.task_id != args["task_id"]:
                raise BusinessApiError(AgentErrorCode.RESOURCE_NOT_FOUND, "任务下不存在该履约")
        else:
            task = await call(get_task_detail.asyncio_detailed, context, task_id=args["task_id"])
            if not task.current_fulfillment_id:
                raise BusinessApiError(AgentErrorCode.TASK_STATE_CONFLICT, "请指定已完成的履约")
            target = required((await detail(context, task.current_fulfillment_id)).fulfillment)
        if context.user_id not in {target.requester_id, target.provider_id}:
            raise BusinessApiError(AgentErrorCode.ACCESS_DENIED, "仅履约双方可互评")
        if target.status not in {FulfillmentStatus.COMPLETED, FulfillmentStatus.DISPUTE_COMPLETED}:
            raise BusinessApiError(AgentErrorCode.TASK_STATE_CONFLICT, "当前履约尚不可评价")
        locked = {**args, "fulfillment_id": required(target.id)}
        return PreparedWrite(
            "提交履约评价",
            locked,
            {
                "taskId": args["task_id"],
                "fulfillmentId": required(target.id),
                "rating": args["rating"],
                "comment": args.get("comment"),
            },
            "互评提交后公开，评价内容无法修改或删除。",
        )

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
            ids = [required(row.id) for row in filtered[start : start + size]]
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
            ids = [
                required(required(item.fulfillment).id)
                for item in or_else(response.items, [])[:size]
            ]
            meta = project(response, "page", "size", "total", "hasMore")
        details = await asyncio.gather(*(detail(context, fulfillment_id) for fulfillment_id in ids))
        return clipped(
            {
                **meta,
                "items": [
                    {
                        "fulfillment": project(item.fulfillment, *FULFILLMENT_FIELDS, "taskId"),
                        "task": required(item.task).to_dict(),
                    }
                    for item in details
                ],
            }
        )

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
        if data.route_hint and runtime.context.user_id in {
            fulfillment.requester_id,
            fulfillment.provider_id,
        }:
            publish_delivery_hint(
                AuthorizedDeliveryHint(
                    required(task.id),
                    required(fulfillment.id),
                    required(fulfillment.status),
                    data.route_hint,
                )
            )
        task_data = task.to_dict()
        if include_full_task:
            task_data = task_projection(
                await call(
                    get_task_detail.asyncio_detailed, runtime.context, task_id=required(task.id)
                ),
                runtime.context,
            )
        accepted = parse_timestamp(fulfillment.accepted_at) if fulfillment.accepted_at else None
        return clipped(
            {
                "fulfillment": project(fulfillment, *FULFILLMENT_FIELDS),
                "task": task_data,
                "coolingPeriodEndsAt": (accepted + timedelta(minutes=5)).isoformat()
                if accepted
                else None,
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
        description: Text1000,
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
        reason: Text300 | None = None,
    ) -> Command:
        """审批后确认完成或带说明驳回凭证。"""
        locked = runtime.state["pending_approval"]["locked_params"]
        if not locked.get("fulfillmentId") or not locked.get("proofId"):
            raise BusinessApiError(AgentErrorCode.APPROVAL_STALE, "缺少待验凭证，请重新确认")
        fulfillment_id = locked["fulfillmentId"]
        proof_id = locked["proofId"]
        if action == CompletionAction.CONFIRM:
            await call(
                confirm_completion.asyncio_detailed,
                runtime.context,
                task_id=task_id,
                body=ConfirmCompletionRequest(fulfillment_id=fulfillment_id, proof_id=proof_id),
                optional=True,
            )
        else:
            if reason is None:
                raise limit_error("驳回完成凭证须填写原因")
            await call(
                reject_completion.asyncio_detailed,
                runtime.context,
                task_id=task_id,
                body=CompletionReasonRequest(
                    fulfillment_id=fulfillment_id, proof_id=proof_id, reason=reason
                ),
                optional=True,
            )
        return tool_result(runtime, {"taskId": task_id, "action": action})

    @tool
    async def withdraw_from_fulfillment(
        task_id: PositiveId,
        reason: Text300,
        runtime: ToolRuntime[AgentRuntimeContext],
    ) -> Command:
        """审批后退出本人当前履约，核对冷静期与信用扣分。"""
        locked = runtime.state["pending_approval"]["locked_params"]
        _, data = await current(
            runtime.context,
            task_id,
            {FulfillmentStatus.IN_PROGRESS},
            role=ListMyFulfillmentsRole.PROVIDER,
        )
        fulfillment = required(data.fulfillment)
        if (
            required(fulfillment.id) != locked["fulfillmentId"]
            or (6 if cooling_period_expired(fulfillment) else 0) != locked["creditPenalty"]
        ):
            raise BusinessApiError(AgentErrorCode.APPROVAL_STALE, "履约或冷静期已变化，请重新确认")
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
        text: Text500,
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
        rating: Rating,
        runtime: ToolRuntime[AgentRuntimeContext],
        fulfillment_id: PositiveId | None = None,
        comment: Text500 | None = None,
    ) -> Command:
        """审批后提交履约互评。1 至 2 星须填写评语。"""
        locked = runtime.state["pending_approval"]["locked_params"]
        result = await call(
            create_review.asyncio_detailed,
            runtime.context,
            task_id=task_id,
            body=CreateReviewRequest(
                rating=rating, fulfillment_id=locked["fulfillment_id"], comment=comment or UNSET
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
        "submit_completion_proof": prepare_submit,
        "handle_completion_proof": prepare_handle,
        "withdraw_from_fulfillment": prepare_withdraw,
        "manage_task_dispute": prepare_dispute,
        "submit_fulfillment_review": prepare_review,
    }
