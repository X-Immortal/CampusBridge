from enum import StrEnum
from typing import Annotated

from langchain.tools import tool
from langgraph.types import Command
from pydantic import Field

from campusbridge_agent.clients.business_api import BusinessApi, or_else, required
from campusbridge_agent.clients.generated.api.disputes import evidence, open_with_images
from campusbridge_agent.clients.generated.api.reviews import create_review
from campusbridge_agent.clients.generated.api.tasks import (
    confirm_completion,
    list_my_tasks,
    reject_completion,
    submit_completion_with_images,
)
from campusbridge_agent.clients.generated.models.completion_proof_view import CompletionProofView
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
from campusbridge_agent.clients.generated.models.submit_completion_request import (
    SubmitCompletionRequest,
)
from campusbridge_agent.clients.generated.models.task_detail_view_reward_type import (
    TaskDetailViewRewardType,
)
from campusbridge_agent.clients.generated.models.task_detail_view_status import TaskDetailViewStatus
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.clients.tasks import load_task
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import Page, PositiveId, Reason, Size
from campusbridge_agent.tools.common import (
    BusinessTool,
    PreparedWrite,
    ToolData,
    confirm,
    invalid,
    json_fields,
    paged,
    task_page,
    tool_result,
)
from campusbridge_agent.tools.state import (
    BusinessRuntime,
    ToolState,
    approved_params,
    locked_reference,
)
from campusbridge_agent.tools.tasks import task_projection, task_reference, task_result


def proof_summary(proof: CompletionProofView) -> ToolData:
    return json_fields(
        id=proof.id,
        task_id=proof.task_id,
        delivery_deadline=proof.delivery_deadline,
        submitted_at=proof.submitted_at,
        rejected_at=proof.rejected_at,
        reject_reason=proof.reject_reason,
    )


class CompletionAction(StrEnum):
    CONFIRM = "confirm"
    REJECT = "reject"


class DisputeMode(StrEnum):
    OPEN = "open"
    ADD_EVIDENCE = "add_evidence"


def fulfillment_tools(business: BusinessApi) -> list[BusinessTool]:
    call = business.call

    async def prepare_handle(
        context: AgentRuntimeContext,
        state: ToolState,
        *,
        task_id: int,
        action: CompletionAction,
        reason: str | None,
    ) -> PreparedWrite:
        task = await load_task(business, context, task_id)
        if (
            task.requester_id != context.user_id
            or task.status != TaskDetailViewStatus.PENDING_CONFIRMATION
        ):
            raise invalid("只能验收本人发布且待验收的任务")
        pending = next(
            (
                item
                for item in or_else(task.submissions, [])
                if item.proof and not item.proof.rejected_at
            ),
            None,
        )
        if pending is None:
            raise invalid("未找到待验凭证，请重新查看任务")
        proof = required(pending.proof)
        if proof.task_id != task_id:
            raise invalid("凭证与任务不匹配")
        seen = context.viewed
        if seen.task_id == task.id and seen.proof_id and seen.proof_id != proof.id:
            raise invalid("凭证已更换，请重新查看本轮凭证后再决定")
        attachments = len(or_else(pending.attachments, []))
        if attachments and (seen.task_id != task.id or context.native_proof_id != proof.id):
            raise invalid("请在原生履约详情核对本轮图片后再提交操作")
        locked = json_fields(
            task_id=task_id,
            action=action,
            title=task.title,
            reward_type=task.reward_type,
            reward_amount=task.reward_amount,
            proof_id=required(proof.id),
            attachment_count=attachments,
            description=required(proof.description),
            submitted_at=proof.submitted_at,
            delivery_deadline=proof.delivery_deadline,
        )
        if action == CompletionAction.CONFIRM:
            if reason:
                raise invalid("仅退回凭证时可填写退回原因")
            notice = "确认后完成履约。"
            if task.reward_type == TaskDetailViewRewardType.ONLINE:
                notice += f"托管的 {task.reward_amount} 元报酬将结算给接单者。"
            return PreparedWrite("确认完成凭证", locked, notice)
        if not reason:
            raise invalid("请填写退回原因")
        locked["reason"] = reason
        return PreparedWrite("退回完成凭证", locked, "退回后由接单者补交凭证。")

    async def prepare_dispute(
        context: AgentRuntimeContext,
        state: ToolState,
        *,
        mode: DisputeMode,
        text: str,
        task_id: int | None,
        dispute_id: int | None,
    ) -> PreparedWrite:
        if mode == DisputeMode.OPEN:
            if task_id is None or dispute_id is not None:
                raise invalid("发起争议只需指定任务编号")
            return PreparedWrite(
                "发起履约争议",
                json_fields(mode=mode, task_id=task_id, text=text),
                "发起争议后暂停自动确认与结算。",
            )
        if dispute_id is None or task_id is not None:
            raise invalid("补充举证只需指定争议编号")
        if len(text) > 300:
            raise invalid("补充举证说明最多 300 字")
        return PreparedWrite(
            "补充争议举证",
            json_fields(mode=mode, dispute_id=dispute_id, text=text),
            "补充说明将写入争议记录。",
        )

    @tool
    async def list_my_fulfillments(
        runtime: BusinessRuntime,
        role: ListMyTasksRole | None = None,
        status: ListMyTasksStatus = ListMyTasksStatus.IN_PROGRESS,
        page: Page = 1,
        size: Size = 5,
    ) -> Command[str]:
        """按本人角色和任务状态查询履约进度，默认查看执行中的任务。"""
        response = await call(
            runtime.context,
            list_my_tasks.asyncio_detailed(
                client=business.client, role=role or UNSET, status=status, page=page, size=size
            ),
        )
        return tool_result(
            runtime,
            paged(
                response,
                lambda row: json_fields(
                    id=row.id,
                    title=row.title,
                    provider_id=row.provider_id,
                    requester_id=row.requester_id,
                    accepted_at=row.accepted_at,
                    delivery_deadline=row.delivery_deadline,
                    status=row.status,
                ),
                size=size,
            ),
        )

    @tool
    async def get_fulfillment_detail(
        task_id: PositiveId,
        runtime: BusinessRuntime,
    ) -> Command[str]:
        """按任务编号查询交付记录、退回说明及争议状态。"""
        task = await load_task(business, runtime.context, task_id)
        ref = task_reference(task)
        for submission in or_else(task.submissions, []):
            if submission.proof and not submission.proof.rejected_at:
                ref["proof_id"] = required(submission.proof.id)
        return task_result(
            runtime,
            {
                **task_projection(task),
                "submissions": [
                    {
                        **proof_summary(required(item.proof)),
                        "attachmentCount": len(or_else(item.attachments, [])),
                    }
                    for item in or_else(task.submissions, [])
                ],
                "dispute": json_fields(
                    id=task.dispute.id,
                    status=task.dispute.status,
                    ruling=task.dispute.ruling,
                )
                if task.dispute
                else {},
                "negotiations": [
                    json_fields(
                        id=item.id,
                        status=item.status,
                        initiator_id=item.initiator_id,
                        expires_at=item.expires_at,
                        reason=item.reason,
                        rejection_reason=item.rejection_reason,
                        expiry_reason=item.expiry_reason,
                        handled_at=item.handled_at,
                    )
                    for item in or_else(task.negotiations, [])
                ],
            },
            ref,
        )

    @tool
    async def list_task_deadline_changes(
        task_id: PositiveId,
        runtime: BusinessRuntime,
        page: Page = 1,
        size: Size = 5,
    ) -> Command[str]:
        """按任务分页查看延期与补交造成的期限变化。"""
        task = await load_task(business, runtime.context, task_id)
        changes = [
            row for row in or_else(task.history, []) if row.original_deadline and row.new_deadline
        ]
        return tool_result(
            runtime,
            task_page(
                task_id,
                changes,
                page,
                size,
                lambda row: json_fields(
                    event_type=row.event_type,
                    original_deadline=row.original_deadline,
                    new_deadline=row.new_deadline,
                    note=row.note,
                    created_at=row.created_at,
                    operator_id=row.operator_id,
                ),
            ),
        )

    @tool
    async def submit_completion_proof(
        task_id: PositiveId,
        description: Annotated[str, Field(min_length=1, max_length=1000, pattern=r"\S")],
        runtime: BusinessRuntime,
    ) -> Command[str]:
        """审批后提交纯文字完成凭证，带图请从原生页面上传。"""
        result = await call(
            runtime.context,
            submit_completion_with_images.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                body=SubmitCompletionRequest(description=description),
            ),
        )
        return tool_result(runtime, proof_summary(result))

    @tool
    async def handle_completion_proof(
        task_id: PositiveId,
        action: CompletionAction,
        runtime: BusinessRuntime,
        reason: Reason | None = None,
    ) -> Command[str]:
        """审批后确认完成或带说明驳回凭证。"""
        proof_id = locked_reference(approved_params(runtime), "proofId")
        if action == CompletionAction.CONFIRM:
            await call(
                runtime.context,
                confirm_completion.asyncio_detailed(
                    client=business.client,
                    task_id=task_id,
                    body=ConfirmCompletionRequest(proof_id=proof_id),
                ),
                optional=True,
            )
        else:
            assert reason is not None
            await call(
                runtime.context,
                reject_completion.asyncio_detailed(
                    client=business.client,
                    task_id=task_id,
                    body=CompletionReasonRequest(proof_id=proof_id, reason=reason),
                ),
                optional=True,
            )
        return tool_result(runtime, {"taskId": task_id, "action": action})

    @tool
    async def manage_task_dispute(
        mode: DisputeMode,
        text: Annotated[str, Field(min_length=1, max_length=500, pattern=r"\S")],
        runtime: BusinessRuntime,
        task_id: PositiveId | None = None,
        dispute_id: PositiveId | None = None,
    ) -> Command[str]:
        """审批后发起履约争议或补充文字举证。"""
        if mode == DisputeMode.OPEN:
            assert task_id is not None
            result = await call(
                runtime.context,
                open_with_images.asyncio_detailed(
                    client=business.client, task_id=task_id, body=OpenDisputeRequest(reason=text)
                ),
            )
            data = json_fields(
                id=result.id,
                task_id=result.task_id,
                status=result.status,
            )
        else:
            assert dispute_id is not None
            await call(
                runtime.context,
                evidence.asyncio_detailed(
                    client=business.client, id=dispute_id, body=DisputeEvidenceRequest(note=text)
                ),
                optional=True,
            )
            data = {"id": dispute_id, "evidenceAdded": True}
        return tool_result(runtime, data)

    @tool
    async def submit_fulfillment_review(
        task_id: PositiveId,
        rating: Annotated[int, Field(ge=1, le=5, strict=True)],
        runtime: BusinessRuntime,
        comment: Annotated[str, Field(max_length=500)] | None = None,
    ) -> Command[str]:
        """审批后提交履约互评。1 至 2 星须填写评语。"""
        result = await call(
            runtime.context,
            create_review.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                body=CreateReviewRequest(rating=rating, comment=comment or UNSET),
            ),
        )
        return tool_result(
            runtime,
            json_fields(
                id=result.id,
                task_id=result.task_id,
                rating=result.rating,
            ),
        )

    return [
        BusinessTool(list_my_fulfillments),
        BusinessTool(get_fulfillment_detail),
        BusinessTool(list_task_deadline_changes),
        BusinessTool(
            submit_completion_proof, confirm("提交完成凭证", "提交后由发布者确认或驳回。")
        ),
        BusinessTool(handle_completion_proof, prepare_handle),
        BusinessTool(manage_task_dispute, prepare_dispute),
        BusinessTool(
            submit_fulfillment_review, confirm("提交履约评价", "评价提交后公开，无法修改或删除。")
        ),
    ]
