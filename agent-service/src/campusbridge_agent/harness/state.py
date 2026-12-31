from enum import StrEnum

from langchain_core.messages import BaseMessage
from langchain_core.runnables import RunnableConfig
from langgraph.types import StateSnapshot

from campusbridge_agent.schemas import ApiInput, ApiModel, JsonObject


def graph_config(thread_id: str) -> RunnableConfig:
    return {"configurable": {"thread_id": thread_id}}


# StateSnapshot.values is untyped. Read the two channels exposed by ConversationState here.
def snapshot_messages(snapshot: StateSnapshot) -> list[BaseMessage]:
    return snapshot.values.get("messages", [])


def steer_offset(snapshot: StateSnapshot) -> int:
    return snapshot.values.get("steer_offset", 0)


class ExecutionState(StrEnum):
    IDLE = "idle"
    RUNNING = "running"
    WAITING = "waiting"


class ApprovalDecision(StrEnum):
    APPROVE = "approve"
    REJECT = "reject"


class ApprovalReply(ApiInput):
    type: ApprovalDecision


class InterruptReason(StrEnum):
    ASK_USER = "ask_user"
    TOOL_APPROVAL = "tool_approval"


class ApprovalDetail(ApiModel):
    tool_call_id: str
    action_name: str
    action_title: str
    summary: JsonObject
    risk_summary: str
