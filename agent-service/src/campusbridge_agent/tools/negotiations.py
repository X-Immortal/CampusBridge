from typing import Annotated

from langchain.tools import tool
from langchain_core.messages import ToolMessage
from pydantic import StringConstraints

from campusbridge_agent.clients.business_api import BusinessApi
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
from campusbridge_agent.clients.generated.models.propose_negotiation_request import (
    ProposeNegotiationRequest,
)
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.schemas import Deadline, PositiveId, Reason, business_time
from campusbridge_agent.tools.common import (
    BusinessRuntime,
    BusinessTool,
    invalid,
    json_fields,
    tool_result,
)

RejectionReason = Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)]


def negotiation_tools(business: BusinessApi) -> list[BusinessTool]:
    call = business.call

    @tool
    async def extend_task_deadline(
        task_id: PositiveId,
        delivery_deadline: Deadline,
        runtime: BusinessRuntime,
    ) -> ToolMessage:
        """发布者延长交付期限。新时间须带时区。"""
        result = await call(
            runtime.context,
            extend_task.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                body=ExtendTaskRequest(delivery_deadline=business_time(delivery_deadline)),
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
    ) -> ToolMessage:
        """按解除申请编号同意、拒绝或撤回，仅拒绝时可填写理由。"""
        if action != ReleaseAction.REJECT and rejection_reason:
            raise invalid("仅拒绝解除申请时可填写拒绝理由")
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
    ) -> ToolMessage:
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
        BusinessTool(extend_task_deadline),
        BusinessTool(handle_task_release),
        BusinessTool(request_task_release),
    ]
