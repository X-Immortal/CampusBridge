from enum import StrEnum
from typing import Annotated, NotRequired, TypedDict

from langchain.agents import AgentState
from langchain_core.runnables import RunnableConfig
from pydantic import Field

from campusbridge_agent.clients.generated.models.task_detail_view_my_role import (
    TaskDetailViewMyRole,
)
from campusbridge_agent.schemas import ApiModel, ApprovalParams, PendingApproval


def graph_config(thread_id: str) -> RunnableConfig:
    return {"configurable": {"thread_id": thread_id}}


class ApprovalDecision(StrEnum):
    APPROVE = "approve"
    REJECT = "reject"


class ActiveTaskContext(TypedDict):
    task_id: int
    terms_version: NotRequired[int]
    proof_id: NotRequired[int]
    native_proof_id: NotRequired[int]
    fulfillment_id: NotRequired[int]
    role_in_task: NotRequired[TaskDetailViewMyRole]


def merge_task_context(
    current: ActiveTaskContext | None, update: ActiveTaskContext | None
) -> ActiveTaskContext | None:
    if not current or not update or current["task_id"] != update["task_id"]:
        return update
    merged: ActiveTaskContext = {**current, **update}
    if merged.get("proof_id") != current.get("proof_id"):
        merged.pop("native_proof_id", None)
    return merged


def merge_surfaces(
    current: dict[str, list[dict]], updates: dict[str, list[dict]]
) -> dict[str, list[dict]]:
    surfaces = dict(current)
    for key, operations in updates.items():
        surfaces.pop(key, None)
        if operations:
            surfaces[key] = operations
    return dict(list(surfaces.items())[-12:])


class CampusBridgeAgentState(AgentState):
    active_draft_version: NotRequired[int | None]
    active_draft_id: NotRequired[int | None]
    active_task_context: NotRequired[Annotated[ActiveTaskContext | None, merge_task_context]]
    ui_surfaces: NotRequired[Annotated[dict[str, list[dict]], merge_surfaces]]
    pending_approval: NotRequired[PendingApproval | None]
    context_summary: NotRequired[str | None]
    summary_until_message_id: NotRequired[str | None]
    cleared_tools_until_message_id: NotRequired[str | None]


class TaskContextView(ApiModel):
    task_id: int
    terms_version: int | None = None
    proof_id: int | None = None
    fulfillment_id: int | None = None
    role_in_task: TaskDetailViewMyRole | None = None


class ApprovalView(ApiModel):
    approval_id: str
    action_name: str
    risk_summary: str


class ApprovalDetail(ApprovalView):
    summary: ApprovalParams = Field(validation_alias="locked_params")
