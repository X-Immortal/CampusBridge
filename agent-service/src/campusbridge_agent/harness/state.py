from enum import StrEnum
from typing import Annotated, NotRequired

from langchain.agents import AgentState
from langchain_core.runnables import RunnableConfig

from campusbridge_agent.schemas import ApiInput, ApiModel, JsonObject
from campusbridge_agent.ui.canvas import Canvas, merge_canvases


def graph_config(thread_id: str) -> RunnableConfig:
    return {"configurable": {"thread_id": thread_id}}


class ApprovalDecision(StrEnum):
    APPROVE = "approve"
    REJECT = "reject"


class ApprovalReply(ApiInput):
    type: ApprovalDecision


class InterruptReason(StrEnum):
    ASK_USER = "ask_user"
    TOOL_APPROVAL = "tool_approval"


class CampusBridgeAgentState(AgentState):
    canvases: NotRequired[Annotated[dict[str, Canvas], merge_canvases]]


class ApprovalDetail(ApiModel):
    tool_call_id: str
    action_name: str
    action_title: str
    summary: JsonObject
    risk_summary: str
