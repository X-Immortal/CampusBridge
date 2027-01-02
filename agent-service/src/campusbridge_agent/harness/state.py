from enum import StrEnum

from langchain_core.messages import BaseMessage
from langchain_core.runnables import RunnableConfig
from langgraph.types import StateSnapshot
from pydantic import Field

from campusbridge_agent.harness.targets import ApprovalTarget
from campusbridge_agent.schemas import ApiInput, ApiModel, JsonObject


def graph_config(thread_id: str) -> RunnableConfig:
    return {"configurable": {"thread_id": thread_id}}


# StateSnapshot.values is untyped. Read ConversationState channels here.
def snapshot_messages(snapshot: StateSnapshot) -> list[BaseMessage]:
    return snapshot.values.get("messages", [])


def input_offset(snapshot: StateSnapshot) -> int:
    return snapshot.values.get("input_offset", 0)


def unfinished(snapshot: StateSnapshot) -> bool:
    return snapshot.values.get("unfinished", False)


def can_continue(snapshot: StateSnapshot, *, has_queued_input: bool) -> bool:
    """Check an idle thread for work left by the previous run."""
    return unfinished(snapshot) or has_queued_input


class ExecutionState(StrEnum):
    IDLE = "idle"
    RUNNING = "running"
    WAITING = "waiting"


class ApprovalDecision(StrEnum):
    APPROVE = "approve"
    REJECT = "reject"


class ApprovalReply(ApiInput):
    type: ApprovalDecision


class ApprovalResume(ApprovalReply):
    """Keep the server's target snapshot beside the validated decision in LangGraph."""

    target: ApprovalTarget | None = None

    def wire(self) -> JsonObject:
        return self.model_dump(mode="json", by_alias=True, exclude_none=True)


class InterruptReason(StrEnum):
    ASK_USER = "ask_user"
    TOOL_APPROVAL = "tool_approval"


class ApprovalDetail(ApiModel):
    tool_call_id: str
    action_name: str
    action_title: str
    summary: JsonObject
    risk_summary: str
    target: ApprovalTarget | None = Field(default=None, exclude_if=lambda value: value is None)
