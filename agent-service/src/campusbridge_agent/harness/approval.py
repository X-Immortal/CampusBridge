import logging
from collections.abc import Awaitable, Callable
from datetime import UTC, datetime
from time import perf_counter
from typing import Any

from langchain.agents.middleware import HumanInTheLoopMiddleware
from langchain_core.messages import ToolMessage
from langgraph.prebuilt.tool_node import ToolCallRequest
from langgraph.types import Command
from pydantic import BaseModel, ValidationError

from campusbridge_agent.clients.business_api import BusinessApiError, WriteNotSent
from campusbridge_agent.errors import UNCERTAIN_WRITE_NOTICE, AgentErrorCode
from campusbridge_agent.harness.state import (
    ApprovalDecision,
    CampusBridgeAgentState,
)
from campusbridge_agent.memory.settings import AccountSettings
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import JsonObject
from campusbridge_agent.tools.common import result_message
from campusbridge_agent.tools.registry import CONFIRMATIONS, WRITE_TOOLS, ToolRegistry

logger = logging.getLogger(__name__)


def business_error(call_id: str, exc: BusinessApiError, *, writing: bool) -> ToolMessage:
    payload: JsonObject = {
        "code": str(exc.code),
        "message": exc.message,
        "errors": [{"field": i["field"], "message": i["message"]} for i in exc.errors],
    }
    if writing and exc.http_status >= 500 and not isinstance(exc, WriteNotSent):
        payload.update(outcome="unknown", message=f"{exc.message}。{UNCERTAIN_WRITE_NOTICE}")
    return result_message(call_id, payload, status="error")


class BusinessTools(HumanInTheLoopMiddleware[CampusBridgeAgentState, AgentRuntimeContext, Any]):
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
        context = request.runtime.context
        assert isinstance(context, AgentRuntimeContext) and call_id is not None
        pending = context.run.approvals.get(call_id)
        started = perf_counter()
        try:
            self.registry.check_access(name, context)
            if pending or (
                name in self.interrupt_on
                and (await self.accounts.get(context.user_id)).confirm_important_actions
            ):
                schema = self.registry.tools[name].tool_call_schema
                assert isinstance(schema, type) and issubclass(schema, BaseModel)
                schema.model_validate(call["args"])
                result = await super().awrap_tool_call(request, handler)
            else:
                result = await handler(request)
            assert isinstance(result, ToolMessage)
        except BusinessApiError as exc:
            result = business_error(call_id, exc, writing=name in WRITE_TOOLS)
        except ValidationError as exc:
            result = result_message(
                call_id,
                {
                    "code": AgentErrorCode.VALIDATION_FAILED,
                    "message": "工具参数不符合约束",
                    "errors": [
                        {"field": ".".join(map(str, e["loc"])), "message": e["msg"]}
                        for e in exc.errors()
                    ],
                },
                status="error",
            )
        if pending:
            decision = context.run.decision
            if decision == ApprovalDecision.REJECT:
                result = result_message(
                    call_id, {"code": "REJECTED", "message": "用户拒绝了本次操作"}, status="error"
                )
            result.response_metadata.update(
                approval=pending.model_dump(by_alias=True), decision=decision
            )
        result.name = name
        result.response_metadata["createdAt"] = datetime.now(UTC).isoformat()
        logger.info(
            "Business tool trace_id=%s name=%s call_id=%s decision=%s status=%s duration_ms=%.1f",
            context.trace_id,
            name,
            call_id,
            context.run.decision if pending else None,
            result.status,
            (perf_counter() - started) * 1000,
        )
        return result
