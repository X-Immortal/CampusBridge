import hashlib
import json
import logging
from collections.abc import Awaitable, Callable, Iterable
from dataclasses import replace
from datetime import UTC, datetime
from time import perf_counter
from typing import Any, cast
from uuid import uuid4

from langchain.agents.middleware import AgentMiddleware, HumanInTheLoopMiddleware
from langchain.agents.middleware.human_in_the_loop import (
    DecisionType,
    InterruptOnConfig,
)
from langchain_core.messages import AIMessage, ToolCall, ToolMessage
from langgraph.prebuilt.tool_node import ToolCallRequest
from langgraph.runtime import Runtime
from langgraph.types import Command, interrupt
from pydantic import BaseModel, JsonValue, TypeAdapter, ValidationError

from campusbridge_agent.clients.business_api import BusinessApiError, ConnectionUnavailable
from campusbridge_agent.clients.tasks import TaskReadError
from campusbridge_agent.errors import (
    UNCERTAIN_WRITE_NOTICE,
    AgentErrorCode,
    BusinessCode,
    FieldIssue,
)
from campusbridge_agent.harness.state import (
    ApprovalDecision,
    ApprovalDetail,
    CampusBridgeAgentState,
    InterruptReason,
)
from campusbridge_agent.memory.executions import Executions
from campusbridge_agent.memory.schema import ExecutionStatus
from campusbridge_agent.memory.settings import AccountSettings
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import JsonObject, PendingApproval
from campusbridge_agent.tools.common import ToolData, model_output
from campusbridge_agent.tools.registry import ToolRegistry

logger = logging.getLogger(__name__)
WRITE_RESULT = TypeAdapter(ToolData)
type ToolHandler = Callable[[ToolCallRequest], Awaitable[ToolMessage | Command[str]]]


def param_digest(arguments: JsonObject, locked: JsonObject) -> str:
    canonical = json.dumps(
        [arguments, locked], ensure_ascii=False, sort_keys=True, separators=(",", ":")
    )
    return hashlib.sha256(canonical.encode()).hexdigest()


def matches_call(call: ToolCall, approval: PendingApproval) -> bool:
    return call["id"] == approval["tool_call_id"] and call["name"] == approval["action_name"]


def needs_confirmation(request: ToolCallRequest) -> bool:
    proposal = request.state.get("prepared_writes", {}).get(request.tool_call["id"])
    return bool(proposal and proposal["requires_confirmation"])


def matches_proposal(call: ToolCall, approval: PendingApproval) -> bool:
    return (
        matches_call(call, approval)
        and param_digest(call["args"], approval["locked_params"]) == approval["param_digest"]
    )


def error_message(
    call_id: str,
    code: AgentErrorCode | BusinessCode,
    message: str,
    errors: list[FieldIssue] | None = None,
) -> ToolMessage:
    issues: list[JsonValue] = [
        {"field": item["field"], "message": item["message"]} for item in errors or []
    ]
    payload: ToolData = {"code": str(code), "message": message, "errors": issues}
    return ToolMessage(
        model_output(payload),
        tool_call_id=call_id,
        status="error",
    )


class PrepareWrites(AgentMiddleware[CampusBridgeAgentState, AgentRuntimeContext, Any]):
    def __init__(self, registry: ToolRegistry, settings: AccountSettings) -> None:
        self.registry = registry
        self.settings = settings

    async def aafter_model(
        self, state: CampusBridgeAgentState, runtime: Runtime[AgentRuntimeContext]
    ) -> dict[str, Any] | None:
        message = state["messages"][-1]
        if not isinstance(message, AIMessage):
            return None
        calls = [call for call in message.tool_calls if call["name"] in self.registry.preflight]
        if not calls:
            return {"prepared_writes": {}} if state.get("prepared_writes") else None
        context = runtime.context
        assert context is not None
        settings = await self.settings.get(context.user_id)
        context = replace(context, settings=settings)
        proposals: dict[str, PendingApproval] = {}
        errors: list[ToolMessage] = []
        for call in calls:
            call_id = call["id"]
            assert call_id is not None
            try:
                proposals[call_id] = await self._prepare(context, state, call, call_id)
            except ValidationError:
                errors.append(
                    error_message(call_id, AgentErrorCode.VALIDATION_FAILED, "操作参数不符合约束")
                )
            except BusinessApiError as exc:
                if exc.http_status == 401:
                    raise
                errors.append(error_message(call_id, exc.code, exc.message, exc.errors))
        return {"messages": errors, "prepared_writes": proposals}

    async def _prepare(
        self,
        context: AgentRuntimeContext,
        state: CampusBridgeAgentState,
        call: ToolCall,
        call_id: str,
    ) -> PendingApproval:
        name = call["name"]
        self.registry.check_access(name, context)
        schema = self.registry.tools[name].tool_call_schema
        assert isinstance(schema, type) and issubclass(schema, BaseModel)
        arguments = dict(schema.model_validate(call["args"]))
        action = await self.registry.preflight[name](context, state, **arguments)
        locked = action.locked_params()
        return PendingApproval(
            approval_id=f"appr_{uuid4().hex}",
            action_name=name,
            action_title=action.action_title,
            tool_call_id=call_id,
            locked_params=locked,
            param_digest=param_digest(call["args"], locked),
            risk_summary=action.risk_summary,
            created_at=datetime.now(UTC).isoformat(),
            requires_confirmation=context.settings.confirm_important_actions,
        )


class ApproveOrReject(HumanInTheLoopMiddleware[CampusBridgeAgentState, AgentRuntimeContext, Any]):
    def __init__(self, names: Iterable[str]) -> None:
        review: InterruptOnConfig = {
            "allowed_decisions": cast(
                list[DecisionType], [decision.value for decision in ApprovalDecision]
            ),
            "when": needs_confirmation,
            "description": "此操作须经用户确认。",
        }
        super().__init__(
            interrupt_on={name: review for name in names},
            interrupt_mode="per_call",
        )

    async def awrap_tool_call(
        self, request: ToolCallRequest, handler: ToolHandler
    ) -> ToolMessage | Command[str]:
        result = await super().awrap_tool_call(request, handler)
        if not needs_confirmation(request):
            return result
        proposal = request.state["prepared_writes"][request.tool_call["id"]]
        if isinstance(result, ToolMessage):
            # A per-call rejection returns a ToolMessage without invoking the handler.
            message = result
            decision = ApprovalDecision.REJECT
        else:
            assert isinstance(result.update, dict)
            assert isinstance(request.runtime.context, AgentRuntimeContext)
            message = result.update["messages"][0]
            decision = request.runtime.context.decision
        message.response_metadata.update(
            createdAt=datetime.now(UTC).isoformat(),
            approval=ApprovalDetail.model_validate(proposal).model_dump(by_alias=True),
            decision=decision,
        )
        return result


class GuardBusinessTools(AgentMiddleware[CampusBridgeAgentState, AgentRuntimeContext, Any]):
    def __init__(self, registry: ToolRegistry, executions: Executions) -> None:
        self.registry = registry
        self.executions = executions

    async def awrap_tool_call(
        self, request: ToolCallRequest, handler: ToolHandler
    ) -> ToolMessage | Command[str]:
        context = request.runtime.context
        assert isinstance(context, AgentRuntimeContext)
        call = request.tool_call
        call_id = call["id"]
        assert call_id is not None
        started = perf_counter()
        try:
            if call["name"] in self.registry.preflight:
                approval: PendingApproval | None = request.state.get("prepared_writes", {}).get(
                    call_id
                )
                if (
                    not approval
                    or (
                        approval["requires_confirmation"]
                        and context.approved_id != approval["approval_id"]
                    )
                    or not matches_proposal(call, approval)
                ):
                    return error_message(
                        call_id, AgentErrorCode.APPROVAL_STALE, "审批状态或参数已变更"
                    )
                if (
                    not approval["requires_confirmation"]
                    and context.approved_id != approval["approval_id"]
                ):
                    restore = self.registry.restore.get(call["name"])
                    if restore:
                        restored = await restore(context, approval["locked_params"])
                        if restored is None:
                            return error_message(
                                call_id, AgentErrorCode.APPROVAL_STALE, "草稿已变更，请重新读取"
                            )
                        request = replace(
                            request, runtime=replace(request.runtime, context=restored)
                        )
                return await self._write(request, handler, context, approval)
            try:
                self.registry.check_access(call["name"], context)
                return await handler(request)
            except BusinessApiError as exc:
                if exc.http_status == 401:
                    raise
                return error_message(call_id, exc.code, exc.message, exc.errors)
            except ValueError:
                return error_message(
                    call_id, AgentErrorCode.VALIDATION_FAILED, "工具参数不符合约束"
                )
        finally:
            logger.info(
                "Tool completed trace_id=%s name=%s duration_ms=%.1f",
                context.trace_id,
                call["name"],
                (perf_counter() - started) * 1000,
            )

    async def _write(
        self,
        request: ToolCallRequest,
        handler: ToolHandler,
        context: AgentRuntimeContext,
        approval: PendingApproval,
    ) -> Command[str]:
        call_id = approval["tool_call_id"]
        retries = context.write_retry_count if context.approved_id == approval["approval_id"] else 0
        for attempt in range(retries):
            decision = self._retry_interrupt(approval, attempt + 1)
            if decision["type"] == ApprovalDecision.REJECT:
                return self._result(
                    error_message(call_id, AgentErrorCode.REJECTED, "用户拒绝了该操作")
                )

        if not await self.executions.claim(context, approval):
            return await self._already_claimed(context, approval)
        try:
            output = await handler(request)
        except BusinessApiError as exc:
            return await self._write_error(context, approval, exc)

        assert isinstance(output, Command) and isinstance(output.update, dict)
        message: ToolMessage = output.update["messages"][0]
        data = WRITE_RESULT.validate_json(message.text)
        await self.executions.finish(context, approval, ExecutionStatus.SUCCEEDED, data)
        return output

    async def _already_claimed(
        self, context: AgentRuntimeContext, approval: PendingApproval
    ) -> Command[str]:
        call_id = approval["tool_call_id"]
        stored = await self.executions.get(context, approval["approval_id"])
        if (
            stored
            and stored.status == ExecutionStatus.SUCCEEDED
            and stored.param_digest == approval["param_digest"]
        ):
            return self._result(
                ToolMessage(
                    json.dumps(stored.result_summary, ensure_ascii=False), tool_call_id=call_id
                )
            )
        return self._result(
            error_message(
                call_id,
                AgentErrorCode.WRITE_ALREADY_ATTEMPTED,
                "本次操作已处理，请读取最新业务状态",
            )
        )

    async def _write_error(
        self, context: AgentRuntimeContext, approval: PendingApproval, exc: BusinessApiError
    ) -> Command[str]:
        call_id = approval["tool_call_id"]
        if isinstance(exc, (ConnectionUnavailable, TaskReadError)) or exc.http_status == 401:
            await self.executions.release_pending(context, approval["approval_id"])
            self._retry_interrupt(
                approval,
                (context.write_retry_count if context.approved_id == approval["approval_id"] else 0)
                + 1,
                authentication=exc.http_status == 401,
            )
            raise RuntimeError("Write retry resumed without validated context") from None
        if exc.http_status >= 500:
            return self._result(
                error_message(
                    call_id,
                    exc.code,
                    UNCERTAIN_WRITE_NOTICE,
                )
            )
        await self.executions.finish(
            context,
            approval,
            ExecutionStatus.FAILED,
            {"code": exc.code, "message": exc.message},
        )
        return self._result(error_message(call_id, exc.code, exc.message, exc.errors))

    def _result(self, message: ToolMessage) -> Command[str]:
        return Command(update={"messages": [message]})

    def _retry_interrupt(
        self, approval: PendingApproval, retry_count: int, *, authentication: bool = False
    ) -> dict[str, str]:
        return interrupt(
            {
                "type": (
                    InterruptReason.AUTHENTICATION_REQUIRED
                    if authentication
                    else InterruptReason.CONNECTION_RETRY
                ).lower(),
                "message": "请刷新访问令牌后继续审批操作"
                if authentication
                else "未能连接校园服务，请重试",
                "approvalId": approval["approval_id"],
                "retryCount": retry_count,
                "tool_call_id": approval["tool_call_id"],
            }
        )
