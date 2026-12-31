from enum import StrEnum

from langchain_core.runnables import RunnableConfig

from campusbridge_agent.schemas import ApiInput, ApiModel, JsonObject


def graph_config(thread_id: str) -> RunnableConfig:
    return {"configurable": {"thread_id": thread_id}}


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
