import logging
from collections.abc import Awaitable, Callable
from datetime import UTC, datetime
from time import perf_counter
from typing import Any

from langchain.agents import AgentState
from langchain.agents.middleware import HumanInTheLoopMiddleware
from langchain_core.messages import ToolMessage
from langgraph.prebuilt.tool_node import ToolCallRequest
from langgraph.types import Command

from campusbridge_agent.clients.business_api import BusinessApiError, WriteNotSent
from campusbridge_agent.errors import UNCERTAIN_WRITE_NOTICE
from campusbridge_agent.harness.state import (
    ApprovalDecision,
)
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import JsonObject, ToolStatus
from campusbridge_agent.settings import AccountSettings
from campusbridge_agent.tools.catalog import CONFIRMATIONS
from campusbridge_agent.tools.common import result_message
from campusbridge_agent.tools.registry import WRITE_TOOLS, ToolRegistry
from campusbridge_agent.ui.interrupts import approval_detail

logger = logging.getLogger(__name__)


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
        approvals = context.run.approvals
        started = perf_counter()
        try:
            self.registry.validate(name, call["args"])
            if call_id in approvals or (
                name in self.interrupt_on
                and (await self.accounts.get(context.user_id)).confirm_important_actions
            ):
                result = await super().awrap_tool_call(request, handler)
            else:
                result = await handler(request)
            assert isinstance(result, ToolMessage)
        except BusinessApiError as exc:
            result = business_error(call_id, exc, writing=name in WRITE_TOOLS)
        decision = approvals.get(call_id)
        if decision:
            approval = approval_detail(call_id, name, call["args"])
            if decision == ApprovalDecision.REJECT:
                result = result_message(
                    call_id,
                    {"code": "REJECTED", "message": "用户拒绝了本次操作"},
                    status=ToolStatus.ERROR,
                )
            result.response_metadata.update(
                approval=approval.model_dump(mode="json", by_alias=True),
                decision=decision.value,
            )
        result.name = name
        result.response_metadata["createdAt"] = datetime.now(UTC).isoformat()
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
