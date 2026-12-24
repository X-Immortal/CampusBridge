from typing import Annotated, Literal, NotRequired

from langchain.agents import AgentState
from langchain.tools import ToolRuntime
from typing_extensions import TypedDict

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.generated.models.task_detail_view_my_role import (
    TaskDetailViewMyRole,
)
from campusbridge_agent.errors import AgentErrorCode, BusinessApiError
from campusbridge_agent.schemas import ApprovalParams, PendingApproval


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


class ToolUpdates(TypedDict, total=False):
    active_draft_id: int | None
    active_draft_version: int | None
    active_task_context: Annotated[ActiveTaskContext | None, merge_task_context]


class ToolState(AgentState, ToolUpdates):
    pending_approval: NotRequired[PendingApproval | None]


BusinessRuntime = ToolRuntime[AgentRuntimeContext, ToolState]


def approved_params(runtime: BusinessRuntime) -> ApprovalParams:
    approval = runtime.state.get("pending_approval")
    assert approval is not None
    return approval["locked_params"]


def locked_reference(
    params: ApprovalParams, key: Literal["draftId", "termsVersion", "proofId"]
) -> int:
    value = params.get(key)
    if type(value) is not int:
        raise BusinessApiError(AgentErrorCode.APPROVAL_STALE, "审批引用无效，请重新确认")
    return value
