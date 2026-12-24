import logging
from dataclasses import dataclass, replace
from typing import Any

from langchain_core.messages import AIMessage
from langgraph.graph.state import CompiledStateGraph
from langgraph.types import Command, Interrupt, StateSnapshot
from pydantic import JsonValue

from campusbridge_agent.errors import UNCERTAIN_WRITE_NOTICE, AgentError, AgentErrorCode
from campusbridge_agent.harness.approval import param_digest
from campusbridge_agent.harness.state import ApprovalDecision, graph_config
from campusbridge_agent.memory.executions import Executions
from campusbridge_agent.memory.schema import ExecutionStatus
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import PendingApproval
from campusbridge_agent.tools.registry import ToolRegistry

logger = logging.getLogger(__name__)


def stale() -> AgentError:
    return AgentError(AgentErrorCode.APPROVAL_STALE, "审批对应的会话状态已变更，请重新发起审批")


def check_proposal(snapshot: StateSnapshot, pending: PendingApproval) -> None:
    last = next(
        (m for m in reversed(snapshot.values["messages"]) if isinstance(m, AIMessage)), None
    )
    if last is not None:
        for call in last.tool_calls:
            if (
                call["id"] == pending["tool_call_id"]
                and call["name"] == pending["action_name"]
                and param_digest(call["args"], pending["locked_params"]) == pending["param_digest"]
            ):
                return
    raise stale()


@dataclass(frozen=True)
class ApprovalResolver:
    graph: CompiledStateGraph[Any, AgentRuntimeContext, Any, Any]
    executions: Executions
    tools: ToolRegistry

    async def resolve(
        self,
        context: AgentRuntimeContext,
        snapshot: StateSnapshot,
        interrupt: Interrupt | None,
        approval_id: str,
        decision: ApprovalDecision,
    ) -> tuple[AgentRuntimeContext, dict[str, JsonValue] | None]:
        pending: PendingApproval | None = snapshot.values.get("pending_approval")
        if not pending or pending["approval_id"] != approval_id or interrupt is None:
            return context, await self._replay(context, approval_id, decision)

        check_proposal(snapshot, pending)
        name = pending["action_name"]
        retry_count = interrupt.value.get("retryCount", 0)
        logger.info(
            "Approval decision trace_id=%s action=%s decision=%s",
            context.trace_id,
            name,
            decision,
        )
        context = replace(context, approved_id=approval_id, write_retry_count=retry_count)
        if decision == ApprovalDecision.REJECT:
            return context, None

        self.tools.check_access(name, context)
        restore = self.tools.restore.get(name)
        if restore is None:
            return context, None
        restored = await restore(context, pending["locked_params"])
        if restored is None:
            # Retire the panel through the same graph node that issued the interrupt.
            assert context.thread_id is not None
            await self.graph.ainvoke(
                Command(resume={interrupt.id: {"decisions": [{"type": "reject"}]}}),
                graph_config(context.thread_id),
                context=context,
                interrupt_after=["tools" if retry_count else "ApproveOrReject.after_model"],
            )
            raise stale()
        return restored, None

    async def _replay(
        self, context: AgentRuntimeContext, approval_id: str, decision: ApprovalDecision
    ) -> dict[str, JsonValue]:
        saved = await self.executions.get(context, approval_id)
        if saved and saved["status"] == ExecutionStatus.PENDING:
            raise AgentError(AgentErrorCode.WRITE_ALREADY_ATTEMPTED, UNCERTAIN_WRITE_NOTICE)
        if (
            saved
            and saved["status"] == ExecutionStatus.SUCCEEDED
            and decision == ApprovalDecision.APPROVE
        ):
            return saved["result_summary"]["result"]
        raise stale()
