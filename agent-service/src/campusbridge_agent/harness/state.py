from enum import StrEnum

from langchain_core.runnables import RunnableConfig
from langgraph.types import StateSnapshot

from campusbridge_agent.schemas import ApiInput, ApiModel, JsonObject


def graph_config(thread_id: str) -> RunnableConfig:
    return {"configurable": {"thread_id": thread_id}}


def interrupted_run_id(snapshot: StateSnapshot) -> str | None:
    if snapshot.interrupts and snapshot.metadata:
        return snapshot.metadata.get("agent_run_id")
    return None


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
