from typing import Annotated, NotRequired

from langchain.agents import AgentState
from langchain.tools import ToolRuntime
from langchain_core.messages import AIMessage, ToolMessage
from pydantic import ValidationError
from typing_extensions import TypedDict

from campusbridge_agent.clients.generated.models.task_detail_view_my_role import (
    TaskDetailViewMyRole,
)
from campusbridge_agent.errors import AgentErrorCode, BusinessApiError
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import ApprovalReference, PendingApproval, ThreadReferences


class ActiveTaskContext(TypedDict):
    task_id: int
    terms_version: NotRequired[int]
    proof_id: NotRequired[int]
    role_in_task: NotRequired[TaskDetailViewMyRole]


def merge_task_context(
    current: ActiveTaskContext | None, update: ActiveTaskContext | None
) -> ActiveTaskContext | None:
    if not current or not update or current["task_id"] != update["task_id"]:
        return update
    merged: ActiveTaskContext = {**current, **update}
    return merged


class ToolUpdates(TypedDict, total=False):
    active_draft_id: int | None
    active_draft_version: int | None
    active_task_context: Annotated[ActiveTaskContext | None, merge_task_context]


class ToolState(AgentState, ToolUpdates):
    request_id: NotRequired[str]
    prepared_writes: NotRequired[dict[str, PendingApproval]]


BusinessRuntime = ToolRuntime[AgentRuntimeContext, ToolState]


def approved_reference[T: ApprovalReference](runtime: BusinessRuntime, model: type[T]) -> T:
    assert runtime.tool_call_id is not None
    approval = runtime.state.get("prepared_writes", {}).get(runtime.tool_call_id)
    assert approval is not None
    try:
        return model.model_validate(approval["locked_params"])
    except ValidationError as exc:
        raise BusinessApiError(AgentErrorCode.APPROVAL_STALE, "审批引用无效，请重新确认") from exc


def reference_updates(refs: ThreadReferences) -> ToolUpdates:
    updates: ToolUpdates = {}
    if refs.draft_id:
        updates["active_draft_id"] = refs.draft_id
        updates["active_draft_version"] = refs.draft_version
    if refs.task_id:
        task = ActiveTaskContext(task_id=refs.task_id)
        if refs.terms_version:
            task["terms_version"] = refs.terms_version
        if refs.proof_id:
            task["proof_id"] = refs.proof_id
        updates["active_task_context"] = task
    return updates


def parallel_calls(runtime: BusinessRuntime, names: set[str]) -> bool:
    completed: set[str] = set()
    for message in reversed(runtime.state["messages"]):
        if isinstance(message, ToolMessage):
            completed.add(message.tool_call_id)
        if isinstance(message, AIMessage):
            return (
                sum(
                    call["name"] in names and call["id"] not in completed
                    for call in message.tool_calls
                )
                > 1
            )
    return False
