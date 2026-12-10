import hashlib
import json
import logging
from datetime import UTC, datetime
from time import perf_counter
from uuid import uuid4

from langchain.agents.middleware import AgentMiddleware, HumanInTheLoopMiddleware
from langchain_core.messages import AIMessage, ToolMessage
from langgraph.types import Command, interrupt
from pydantic import ValidationError

from campusbridge_agent.clients.business_api import BusinessApiError
from campusbridge_agent.harness.state import PendingApproval
from campusbridge_agent.memory.executions import Executions
from campusbridge_agent.memory.schema import ExecutionStatus
from campusbridge_agent.tools.common import clipped, model_output

logger = logging.getLogger(__name__)
ALLOWED_DECISIONS = ["approve", "reject"]


def param_digest(arguments: dict, locked: dict) -> str:
    canonical = json.dumps(
        [arguments, locked], ensure_ascii=False, sort_keys=True, separators=(",", ":")
    )
    return hashlib.sha256(canonical.encode()).hexdigest()


def matches_pending(request) -> bool:
    approval = request.state.get("pending_approval")
    return bool(approval and request.tool_call["id"] == approval["tool_call_id"])


def error_message(call_id: str, code: str, message: str, errors=None):
    return ToolMessage(
        json.dumps(
            clipped({"code": code, "message": message, "errors": errors or []}), ensure_ascii=False
        ),
        tool_call_id=call_id,
        status="error",
    )


class PrepareApproval(AgentMiddleware):
    def __init__(self, tools, preflight):
        self.writes = {tool.name: tool for tool in tools if tool.name in preflight}
        self.preflight = preflight

    async def aafter_model(self, state, runtime):
        message = state["messages"][-1]
        if not isinstance(message, AIMessage):
            return None
        high_impact = [call for call in message.tool_calls if call["name"] in self.writes]
        if not high_impact:
            return {"pending_approval": None} if state.get("pending_approval") else None
        proposed = high_impact[0]
        call_id = proposed["id"]
        blocked = [
            error_message(call["id"], "REVIEW_ONE_ACTION", "请先处理本轮第一项审批操作")
            for call in message.tool_calls
            if call["id"] != call_id
        ]
        try:
            validated = self.writes[proposed["name"]].tool_call_schema.model_validate(
                proposed["args"]
            )
            action = await self.preflight[proposed["name"]](
                runtime.context, state, validated.model_dump(mode="json", exclude_unset=True)
            )
        except ValidationError:
            blocked.append(
                error_message(call_id, "VALIDATION_FAILED", "待审批操作的参数不符合约束")
            )
            return {"messages": blocked, "pending_approval": None}
        except BusinessApiError as exc:
            if exc.http_status == 401:
                raise
            blocked.append(error_message(call_id, exc.error_code, exc.message, exc.field_errors))
            return {"messages": blocked, "pending_approval": None}
        approval = PendingApproval(
            approval_id=f"appr_{uuid4().hex}",
            action_name=proposed["name"],
            action_title=action.action_title,
            tool_call_id=call_id,
            locked_params=action.locked_params,
            param_digest=param_digest(proposed["args"], action.locked_params),
            state_version=state.get("state_version", 0),
            summary=action.summary,
            risk_summary=action.risk_summary,
            created_at=datetime.now(UTC).isoformat(),
        )
        logger.info(
            "Approval requested trace_id=%s action=%s", runtime.context.trace_id, proposed["name"]
        )
        return {"messages": blocked, "pending_approval": approval}


class ApproveOrReject(HumanInTheLoopMiddleware):
    def __init__(self, names):
        super().__init__(
            interrupt_on={
                name: {
                    "allowed_decisions": ALLOWED_DECISIONS.copy(),
                    "when": matches_pending,
                    "description": "此操作须经用户确认。",
                }
                for name in names
            },
            interrupt_mode="batched",
        )

    async def aafter_model(self, state, runtime):
        update = await super().aafter_model(state, runtime)
        if update and any(
            isinstance(message, ToolMessage) for message in update.get("messages", [])
        ):
            update["pending_approval"] = None
        return update


class GuardBusinessTools(AgentMiddleware):
    def __init__(self, approved_names, executions: Executions, business_names):
        self.approved_names = approved_names
        self.business_names = set(business_names)
        self.executions = executions

    async def awrap_tool_call(self, request, handler):
        started = perf_counter()
        try:
            return await self._run_tool(request, handler)
        finally:
            logger.info(
                "Tool completed trace_id=%s name=%s duration_ms=%.1f",
                request.runtime.context.trace_id,
                request.tool_call["name"],
                (perf_counter() - started) * 1000,
            )

    async def _run_tool(self, request, handler):
        call = request.tool_call
        call_id = call["id"]
        context = request.runtime.context
        approval = request.state.get("pending_approval")
        if call["name"] not in self.approved_names:
            try:
                output = await handler(request)
                if (
                    call["name"] in self.business_names
                    and isinstance(output, ToolMessage)
                    and isinstance(output.content, str)
                ):
                    try:
                        payload = json.loads(output.content)
                    except (ValueError, TypeError):
                        payload = output.content
                    return output.model_copy(update={"content": model_output(payload)})
                return output
            except BusinessApiError as exc:
                if exc.http_status == 401:
                    raise
                return error_message(call_id, exc.error_code, exc.message, exc.field_errors)
            except (ValueError, ValidationError):
                return error_message(call_id, "VALIDATION_FAILED", "工具参数不符合约束")

        if (
            not matches_pending(request)
            or context.approved_id != approval["approval_id"]
            or request.state.get("state_version", 0) != approval["state_version"]
            or param_digest(call["args"], approval["locked_params"]) != approval["param_digest"]
        ):
            return error_message(call_id, "APPROVAL_STALE", "审批状态或参数已变更")
        for attempt in range(context.auth_retry_count):
            decision = self._auth_interrupt(approval, attempt + 1)
            if decision["decisions"][0]["type"] == "reject":
                return self._clear(error_message(call_id, "REJECTED", "用户拒绝了该操作"))

        claimed = await self.executions.claim(context, approval)
        if not claimed:
            stored = await self.executions.get(context, approval["approval_id"])
            if (
                stored["status"] == ExecutionStatus.SUCCEEDED
                and stored["param_digest"] == approval["param_digest"]
            ):
                return self._clear(
                    ToolMessage(
                        json.dumps(stored["result_summary"]["result"], ensure_ascii=False),
                        tool_call_id=call_id,
                    )
                )
            return self._clear(
                error_message(
                    call_id, "WRITE_ALREADY_ATTEMPTED", "本次审批已处理，请读取最新业务状态"
                )
            )

        try:
            output = await handler(request)
        except BusinessApiError as exc:
            if exc.http_status == 401:
                await self.executions.release_auth_failure(context, approval["approval_id"])
                self._auth_interrupt(approval, context.auth_retry_count + 1)
                raise RuntimeError(
                    "Authentication interrupt resumed without validated context"
                ) from None
            if exc.http_status < 500:
                await self.executions.finish(
                    context, approval, ExecutionStatus.FAILED, {"code": exc.error_code}
                )
            return self._clear(
                error_message(call_id, exc.error_code, exc.message, exc.field_errors)
            )
        message = output.update["messages"][0] if isinstance(output, Command) else output
        data = json.loads(message.content)
        if not isinstance(data, dict):
            data = {"result": data}
        await self.executions.finish(context, approval, ExecutionStatus.SUCCEEDED, data)
        if isinstance(output, Command):
            output.update["pending_approval"] = None
            return output
        return self._clear(output)

    def _clear(self, message):
        return Command(update={"messages": [message], "pending_approval": None})

    def _auth_interrupt(self, approval, retry_count):
        return interrupt(
            {
                "type": "authentication_required",
                "message": "请刷新访问令牌后继续审批操作",
                "approvalId": approval["approval_id"],
                "retryCount": retry_count,
            }
        )
