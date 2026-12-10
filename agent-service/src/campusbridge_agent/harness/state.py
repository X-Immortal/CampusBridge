from operator import or_
from typing import Annotated, NotRequired, TypedDict

from langchain.agents import AgentState


class ActiveTaskContext(TypedDict):
    task_id: int
    fulfillment_id: NotRequired[int]
    role_in_task: NotRequired[str]


class PendingApproval(TypedDict):
    approval_id: str
    action_name: str
    action_title: str
    tool_call_id: str
    locked_params: dict
    param_digest: str
    state_version: int
    summary: dict
    risk_summary: str
    created_at: str


class CampusBridgeAgentState(AgentState):
    active_draft: NotRequired[dict | None]
    state_version: NotRequired[int]
    active_task_context: NotRequired[ActiveTaskContext | None]
    ui_surfaces: NotRequired[Annotated[dict[str, list[dict]], or_]]
    pending_approval: NotRequired[PendingApproval | None]
    briefing_done: NotRequired[bool]
