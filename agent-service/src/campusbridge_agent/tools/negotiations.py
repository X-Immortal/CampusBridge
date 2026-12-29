from datetime import datetime
from typing import Annotated

from langchain.tools import tool
from langgraph.types import Command
from pydantic import StringConstraints

from campusbridge_agent.clients.business_api import BusinessApi, or_else, required
from campusbridge_agent.clients.drafts import business_time
from campusbridge_agent.clients.generated.api.tasks import (
    extend_task,
    handle_negotiation,
    propose_negotiation,
)
from campusbridge_agent.clients.generated.models.extend_task_request import ExtendTaskRequest
from campusbridge_agent.clients.generated.models.handle_negotiation_request import (
    HandleNegotiationRequest,
)
from campusbridge_agent.clients.generated.models.handle_negotiation_request_action import (
    HandleNegotiationRequestAction as ReleaseAction,
)
from campusbridge_agent.clients.generated.models.negotiation_view_status import (
    NegotiationViewStatus,
)
from campusbridge_agent.clients.generated.models.propose_negotiation_request import (
    ProposeNegotiationRequest,
)
from campusbridge_agent.clients.generated.models.task_detail_view import TaskDetailView
from campusbridge_agent.clients.generated.models.task_detail_view_reward_type import (
    TaskDetailViewRewardType,
)
from campusbridge_agent.clients.generated.models.task_detail_view_status import TaskDetailViewStatus
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.clients.tasks import load_task
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import ApprovalReference, Deadline, PositiveId, Reason
from campusbridge_agent.tools.common import (
    BusinessTool,
    PreparedWrite,
    invalid,
    json_fields,
    tool_result,
)
from campusbridge_agent.tools.state import (
    BusinessRuntime,
    ToolState,
    approved_reference,
)

RejectionReason = Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)]


class DeadlineExtension(ApprovalReference):
    task_id: PositiveId
    original_deadline: datetime
    delivery_deadline: datetime


def negotiation_tools(business: BusinessApi) -> list[BusinessTool]:
    call = business.call

    async def executing(context: AgentRuntimeContext, task_id: int) -> TaskDetailView:
        task = await load_task(business, context, task_id)
        if task.status != TaskDetailViewStatus.IN_PROGRESS or context.user_id not in (
            task.requester_id,
            task.provider_id,
        ):
            raise invalid("请重新查看任务状态和本人履约角色")
        return task

    async def prepare_extension(
        context: AgentRuntimeContext, state: ToolState, *, task_id: int, delivery_deadline: datetime
    ) -> PreparedWrite:
        task = await executing(context, task_id)
        if task.requester_id != context.user_id:
            raise invalid("仅发布者可延长交付期限")
        deadline = business_time(delivery_deadline)
        original = required(task.delivery_deadline)
        if deadline <= (business_time(original) if original.tzinfo else original):
            raise invalid("新期限须晚于当前交付期限")
        return PreparedWrite(
            "延长交付期限",
            json_fields(title=required(task.title)),
            "交付期限按北京时间更新，待答复的解除申请仍然有效。",
            DeadlineExtension(
                task_id=task_id, original_deadline=original, delivery_deadline=deadline
            ),
        )

    async def prepare_release(
        context: AgentRuntimeContext,
        state: ToolState,
        *,
        task_id: int,
        reason: str | None = None,
        negotiation_id: int | None = None,
        action: ReleaseAction | None = None,
        rejection_reason: str | None = None,
    ) -> PreparedWrite:
        task = await executing(context, task_id)
        pending = next(
            (
                row
                for row in or_else(task.negotiations, [])
                if row.status == NegotiationViewStatus.PENDING
            ),
            None,
        )
        locked = json_fields(
            task_id=task_id, title=task.title, delivery_deadline=task.delivery_deadline
        )
        refund = ""
        if task.reward_type == TaskDetailViewRewardType.ONLINE:
            refund = f"解除后托管的 {task.reward_amount} 元报酬将退回发布者。"
        if action is None:
            assert reason is not None
            locked["reason"] = reason
            if pending:
                raise invalid("已有待答复的解除申请，请先查看履约详情")
            return PreparedWrite(
                "申请解除任务", locked, "对方同意后才解除任务，等待答复期间仍需按时交付。" + refund
            )
        seen = context.refs.selection
        changed = seen.task_id in (None, task_id) and seen.negotiation_id not in (
            None,
            negotiation_id,
        )
        if not pending or pending.id != negotiation_id or changed:
            raise invalid("解除申请已变化，请重新查看履约详情")
        if (pending.initiator_id == context.user_id) != (action == ReleaseAction.WITHDRAW):
            raise invalid("发起人可撤回，另一方可同意或拒绝")
        if action != ReleaseAction.REJECT and rejection_reason:
            raise invalid("仅拒绝解除申请时可填写拒绝理由")
        if rejection_reason:
            locked["rejectionReason"] = rejection_reason
        locked.update(
            json_fields(
                negotiation_id=negotiation_id,
                action=action,
                reason=pending.reason,
                initiator_id=pending.initiator_id,
                expires_at=pending.expires_at,
            )
        )
        if action == ReleaseAction.ACCEPT:
            return PreparedWrite("同意解除任务", locked, "同意后取消任务。" + refund)
        title = "拒绝解除申请" if action == ReleaseAction.REJECT else "撤回解除申请"
        return PreparedWrite(title, locked, "任务继续履行，交付期限不变。")

    @tool
    async def extend_task_deadline(
        task_id: PositiveId,
        delivery_deadline: Deadline,
        runtime: BusinessRuntime,
    ) -> Command[str]:
        """发布者延长交付期限。新时间须带时区。"""
        approved = approved_reference(runtime, DeadlineExtension)
        task = await load_task(business, runtime.context, task_id)
        if required(task.delivery_deadline) != approved.original_deadline:
            raise invalid("交付期限已变化，请重新查看并确认")
        result = await call(
            runtime.context,
            extend_task.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                body=ExtendTaskRequest(delivery_deadline=approved.delivery_deadline),
            ),
        )
        return tool_result(
            runtime,
            json_fields(
                id=result.id,
                status=result.status,
                delivery_deadline=result.delivery_deadline,
            ),
        )

    @tool
    async def handle_task_release(
        task_id: PositiveId,
        negotiation_id: PositiveId,
        action: ReleaseAction,
        runtime: BusinessRuntime,
        rejection_reason: RejectionReason | None = None,
    ) -> Command[str]:
        """按解除申请编号同意、拒绝或撤回，仅拒绝时可填写理由。"""
        result = await call(
            runtime.context,
            handle_negotiation.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                negotiation_id=negotiation_id,
                body=HandleNegotiationRequest(
                    action=action, rejection_reason=rejection_reason or UNSET
                ),
            ),
        )
        return tool_result(
            runtime,
            json_fields(
                id=result.id,
                task_id=task_id,
                status=result.status,
                handled_at=result.handled_at,
            ),
        )

    @tool
    async def request_task_release(
        task_id: PositiveId,
        reason: Reason,
        runtime: BusinessRuntime,
    ) -> Command[str]:
        """发起协商解除，等待对方答复。"""
        result = await call(
            runtime.context,
            propose_negotiation.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                body=ProposeNegotiationRequest(reason=reason),
            ),
        )
        return tool_result(
            runtime,
            json_fields(
                id=result.id,
                task_id=task_id,
                status=result.status,
                expires_at=result.expires_at,
            ),
        )

    return [
        BusinessTool(extend_task_deadline, prepare_extension),
        BusinessTool(handle_task_release, prepare_release),
        BusinessTool(request_task_release, prepare_release),
    ]
