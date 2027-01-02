import logging
from collections.abc import Awaitable, Callable
from time import perf_counter
from typing import Any

from langchain.agents import AgentState
from langchain.agents.middleware import HumanInTheLoopMiddleware
from langchain_core.messages import ToolMessage
from langgraph.errors import GraphInterrupt
from langgraph.prebuilt.tool_node import ToolCallRequest
from langgraph.types import Command, Interrupt

from campusbridge_agent.clients.business_api import BusinessApiError, WriteNotSent
from campusbridge_agent.clients.generated.models.create_task_request_reward_type import (
    CreateTaskRequestRewardType,
)
from campusbridge_agent.clients.generated.models.handle_negotiation_request_action import (
    HandleNegotiationRequestAction,
)
from campusbridge_agent.errors import UNCERTAIN_WRITE_NOTICE
from campusbridge_agent.harness.state import ApprovalDecision, ApprovalDetail
from campusbridge_agent.harness.targets import ApprovalTarget, approval_target
from campusbridge_agent.messages import MessageMetadata, interrupt_value
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import JsonObject, ToolStatus
from campusbridge_agent.settings import AccountSettings
from campusbridge_agent.tools.catalog import CONFIRMATIONS
from campusbridge_agent.tools.common import result_message
from campusbridge_agent.tools.registry import WRITE_TOOLS, ToolRegistry

logger = logging.getLogger(__name__)


def saved_target(pending: Interrupt) -> ApprovalTarget | None:
    value = interrupt_value(pending)
    assert value["type"] == "tool_approval"
    return value.get("target")


def approval_detail(
    call_id: str, name: str, summary: JsonObject, target: ApprovalTarget | None = None
) -> ApprovalDetail:
    """Describe the same tool call in the pending panel and the timeline."""
    title, effect = CONFIRMATIONS[name]
    if (
        name in {"publish_task", "publish_task_draft"}
        and summary.get("rewardType") == CreateTaskRequestRewardType.ONLINE
    ):
        amount = summary.get("rewardAmount")
        effect += (
            f"线上报酬将冻结 {amount} 积分。"
            if amount is not None
            else "线上报酬按金额冻结等额积分。"
        )
    elif name == "handle_task_release":
        action = summary["action"]
        if action in (
            HandleNegotiationRequestAction.REJECT,
            HandleNegotiationRequestAction.WITHDRAW,
        ):
            title = (
                "拒绝解除任务"
                if action == HandleNegotiationRequestAction.REJECT
                else "撤回解除申请"
            )
            effect = "任务继续履行，交付期限不变。"
    return ApprovalDetail(
        tool_call_id=call_id,
        action_name=name,
        action_title=title,
        summary=summary,
        risk_summary=effect,
        target=target,
    )


def business_error(call_id: str, exc: BusinessApiError, *, writing: bool) -> ToolMessage:
    payload: JsonObject = {
        "code": str(exc.code),
        "message": exc.message,
        "errors": [{"field": i["field"], "message": i["message"]} for i in exc.errors],
    }
    if writing and exc.http_status >= 500 and not isinstance(exc, WriteNotSent):
        payload.update(outcome="unknown", message=f"{exc.message}。{UNCERTAIN_WRITE_NOTICE}")
    return result_message(call_id, payload, status=ToolStatus.ERROR)


class BusinessTools(HumanInTheLoopMiddleware[AgentState, AgentRuntimeContext, Any]):
    def __init__(self, registry: ToolRegistry, accounts: AccountSettings) -> None:
        self.registry = registry
        self.accounts = accounts
        super().__init__(
            interrupt_on={
                name: {"allowed_decisions": ["approve", "reject"], "description": title}
                for name, (title, _) in CONFIRMATIONS.items()
            },
            interrupt_mode="per_call",
        )

    async def awrap_tool_call(
        self,
        request: ToolCallRequest,
        handler: Callable[[ToolCallRequest], Awaitable[ToolMessage | Command[Any]]],
    ) -> ToolMessage | Command[Any]:
        call = request.tool_call
        name, call_id = call["name"], call["id"]
        if name not in self.registry.tools:
            return await handler(request)
        # ToolCallRequest exposes ToolRuntime without the graph's state and context parameters.
        context = request.runtime.context  # pyright: ignore[reportUnknownMemberType]
        assert isinstance(context, AgentRuntimeContext) and call_id is not None
        started = perf_counter()
        pending = context.run.resuming.get(call_id)
        target = saved_target(pending) if pending else None
        try:
            self.registry.validate(name, call["args"])
            if pending or (
                name in self.interrupt_on
                and (await self.accounts.get(context.user_id)).confirm_important_actions
            ):
                if not pending:
                    target = await approval_target(self.registry.business, context, call["args"])
                result = await super().awrap_tool_call(request, handler)
            else:
                result = await handler(request)
            assert isinstance(result, ToolMessage)
        except GraphInterrupt as exc:
            # Attach the label to the persisted per-call interrupt, outside executable args.
            if target:
                (prompt,) = exc.args[0]
                prompt.value["target"] = target.model_dump(mode="json", by_alias=True)
            raise
        except BusinessApiError as exc:
            result = business_error(call_id, exc, writing=name in WRITE_TOOLS)
        approval = context.run.approvals.get(call_id)
        decision = approval.type if approval else None
        metadata = MessageMetadata(decision=decision)
        if decision:
            metadata.approval = approval_detail(call_id, name, call["args"], target)
            if decision == ApprovalDecision.REJECT:
                result = result_message(
                    call_id,
                    {"code": "REJECTED", "message": "用户拒绝了本次操作"},
                    status=ToolStatus.ERROR,
                )
        result.name = name
        result.response_metadata.update(metadata.timestamped())
        logger.info(
            "Business tool trace_id=%s name=%s call_id=%s decision=%s status=%s duration_ms=%.1f",
            context.trace_id,
            name,
            call_id,
            decision,
            result.status,
            (perf_counter() - started) * 1000,
        )
        return result
