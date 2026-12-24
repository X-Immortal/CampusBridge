from enum import StrEnum
from typing import Any

from langchain.tools import ToolRuntime, tool
from langchain_core.tools import BaseTool
from langgraph.types import Command

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError, or_else, required
from campusbridge_agent.clients.drafts import RewardType
from campusbridge_agent.clients.generated.api.disputes import evidence, open_with_images
from campusbridge_agent.clients.generated.api.reviews import create_review
from campusbridge_agent.clients.generated.api.tasks import (
    confirm_completion,
    get_task_detail,
    list_my_tasks,
    propose_negotiation,
    reject_completion,
    submit_completion_with_images,
)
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
from campusbridge_agent.clients.generated.models.list_my_tasks_role import ListMyTasksRole
from campusbridge_agent.clients.generated.models.list_my_tasks_status import ListMyTasksStatus
from campusbridge_agent.clients.generated.models.open_dispute_request import OpenDisputeRequest
from campusbridge_agent.clients.generated.models.propose_negotiation_request import (
    ProposeNegotiationRequest,
)
from campusbridge_agent.clients.generated.models.submit_completion_request import (
    SubmitCompletionRequest,
)
from campusbridge_agent.clients.generated.models.task_detail_view_status import TaskDetailViewStatus
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.schemas import Page, PositiveId, Size
from campusbridge_agent.tools.common import (
    Preflight,
    PreparedWrite,
    confirm,
    paged,
    project,
    tool_result,
)
from campusbridge_agent.tools.matching import task_projection, task_reference

PROOF_FIELDS = ("id", "taskId", "deliveryDeadline", "submittedAt", "rejectedAt", "rejectReason")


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

    async def prepare_handle(
        context: AgentRuntimeContext, state: dict, args: dict
    ) -> PreparedWrite:
        task = await call(get_task_detail.asyncio_detailed, context, task_id=args["task_id"])
        if (
            task.requester_id != context.user_id
            or task.status != TaskDetailViewStatus.PENDING_CONFIRMATION
        ):
            raise limit_error("只能验收本人发布且待验收的任务")
        pending = next(
            (
                item
                for item in or_else(task.submissions, [])
                if item.proof and not item.proof.rejected_at
            ),
            None,
        )
        if pending is None:
            raise limit_error("未找到待验凭证，请重新查看任务")
        proof = required(pending.proof)
        if proof.task_id != args["task_id"]:
            raise limit_error("凭证与任务不匹配")
        seen = context.viewed
        if seen.task_id == task.id and seen.proof_id and seen.proof_id != proof.id:
            raise limit_error("凭证已更换，请重新查看本轮凭证后再决定")
        attachments = len(or_else(pending.attachments, []))
        if attachments and (seen.task_id != task.id or context.native_proof_id != proof.id):
            raise limit_error("请在原生履约详情核对本轮图片后再提交操作")
        locked = {
            **args,
            **project(task, "title", "rewardType", "rewardAmount"),
            "proof_id": required(proof.id),
            "attachment_count": attachments,
            "description": required(proof.description),
            **project(proof, "submittedAt", "deliveryDeadline"),
        }
        if args["action"] == CompletionAction.CONFIRM:
            notice = "确认后完成履约。"
            if task.reward_type == RewardType.ONLINE:
                notice += f"托管的 {task.reward_amount} 元报酬将结算给接单者。"
            return PreparedWrite.from_args("确认完成凭证", locked, notice)
        if not args.get("reason"):
            raise limit_error("请填写退回原因")
        return PreparedWrite.from_args("退回完成凭证", locked, "退回后由接单者补交凭证。")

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
        role: ListMyTasksRole | None = None,
        status: ListMyTasksStatus = ListMyTasksStatus.IN_PROGRESS,
        page: Page = 1,
        size: Size = 5,
    ) -> dict[str, Any]:
        """按本人角色和任务状态查询履约进度，默认查看执行中的任务。"""
        response = await call(
            list_my_tasks.asyncio_detailed,
            runtime.context,
            role=role or UNSET,
            status=status,
            page=page,
            size=size,
        )
        return paged(
            response,
            lambda row: project(
                row,
                "id",
                "title",
                "providerId",
                "requesterId",
                "acceptedAt",
                "deliveryDeadline",
                "status",
            ),
            size=size,
        )

    @tool
    async def get_fulfillment_detail(
        task_id: PositiveId,
        runtime: ToolRuntime[AgentRuntimeContext],
    ) -> Command:
        """按任务编号查询交付记录、退回说明及争议状态。"""
        task = await call(get_task_detail.asyncio_detailed, runtime.context, task_id=task_id)
        ref = task_reference(task)
        for submission in or_else(task.submissions, []):
            if submission.proof and not submission.proof.rejected_at:
                ref["proof_id"] = required(submission.proof.id)
        return tool_result(
            runtime,
            {
                **task_projection(task),
                "submissions": [
                    {
                        **project(item.proof, *PROOF_FIELDS),
                        "attachmentCount": len(or_else(item.attachments, [])),
                    }
                    for item in or_else(task.submissions, [])
                ],
                "dispute": project(task.dispute, "id", "status", "ruling"),
                "negotiations": [
                    project(
                        item,
                        "id",
                        "status",
                        "initiatorId",
                        "expiresAt",
                        "reason",
                        "rejectionReason",
                        "expiryReason",
                        "handledAt",
                    )
                    for item in or_else(task.negotiations, [])
                ],
            },
            active_task_context=ref,
        )

    @tool
    async def list_task_deadline_changes(
        task_id: PositiveId,
        runtime: ToolRuntime[AgentRuntimeContext],
        page: Page = 1,
        size: Size = 5,
    ) -> dict[str, Any]:
        """按任务分页查看延期与补交造成的期限变化。"""
        task = await call(get_task_detail.asyncio_detailed, runtime.context, task_id=task_id)
        changes = [
            row for row in or_else(task.history, []) if row.original_deadline and row.new_deadline
        ]
        start = (page - 1) * size
        return {
            "taskId": task_id,
            "page": page,
            "size": size,
            "total": len(changes),
            "hasMore": start + size < len(changes),
            "items": [
                project(
                    row,
                    "eventType",
                    "originalDeadline",
                    "newDeadline",
                    "note",
                    "createdAt",
                    "operatorId",
                )
                for row in changes[start : start + size]
            ],
        }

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
        proof_id = runtime.state["pending_approval"]["locked_params"]["proofId"]
        if action == CompletionAction.CONFIRM:
            await call(
                confirm_completion.asyncio_detailed,
                runtime.context,
                task_id=task_id,
                body=ConfirmCompletionRequest(proof_id=proof_id),
                optional=True,
            )
        else:
            await call(
                reject_completion.asyncio_detailed,
                runtime.context,
                task_id=task_id,
                body=CompletionReasonRequest(proof_id=proof_id, reason=reason or ""),
                optional=True,
            )
        return tool_result(runtime, {"taskId": task_id, "action": action})

    @tool
    async def request_task_release(
        task_id: PositiveId,
        reason: str,
        runtime: ToolRuntime[AgentRuntimeContext],
    ) -> Command:
        """审批后发起协商解除，等待对方答复。"""
        result = await call(
            propose_negotiation.asyncio_detailed,
            runtime.context,
            task_id=task_id,
            body=ProposeNegotiationRequest(reason=reason),
        )
        return tool_result(runtime, project(result, "id", "taskId", "status", "expiresAt"))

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
            data = project(result, "id", "taskId", "status")
        else:
            if dispute_id is None:
                raise limit_error("补证须指定争议编号")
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
        comment: str | None = None,
    ) -> Command:
        """审批后提交履约互评。1 至 2 星须填写评语。"""
        result = await call(
            create_review.asyncio_detailed,
            runtime.context,
            task_id=task_id,
            body=CreateReviewRequest(rating=rating, comment=comment or UNSET),
        )
        return tool_result(runtime, project(result, "id", "taskId", "rating"))

    return [
        list_my_fulfillments,
        get_fulfillment_detail,
        list_task_deadline_changes,
        submit_completion_proof,
        handle_completion_proof,
        request_task_release,
        manage_task_dispute,
        submit_fulfillment_review,
    ], {
        "submit_completion_proof": confirm("提交完成凭证", "提交后由发布者确认或驳回。"),
        "handle_completion_proof": prepare_handle,
        "request_task_release": confirm(
            "申请解除任务", "对方同意后才解除任务，等待答复期间仍需按时交付。"
        ),
        "manage_task_dispute": prepare_dispute,
        "submit_fulfillment_review": confirm("提交履约评价", "评价提交后公开，无法修改或删除。"),
    }
