"""A2UI components and the allowed client actions."""

from enum import StrEnum
from functools import cached_property
from typing import Annotated, Literal, Self

from a2ui.core.schema.common_types import DataBinding
from a2ui.core.schema.v0_9.common_types import Action
from pydantic import (
    Field,
    StrictBool,
    StrictInt,
    StringConstraints,
    model_validator,
)

from campusbridge_agent.clients.generated.models.task_detail_view_status import TaskDetailViewStatus
from campusbridge_agent.schemas import (
    INPUT_LIMIT,
    ApiInput,
    ApiModel,
    Identifier,
    JsonObject,
    PositiveId,
)
from campusbridge_agent.ui.fields import (
    Applicant,
    DraftFields,
    ProofSummary,
    ReviewStats,
    TaskFields,
    TaskProgress,
    TaskSummary,
)

Pointer = Annotated[str, StringConstraints(pattern=r"^(?:/(?:[^~]|~[01])*)?$", max_length=300)]


class UserAction(ApiInput):
    """AG-UI carries a submitted value with the source component identifiers."""

    name: Identifier
    surface_id: Identifier
    source_component_id: Identifier
    context: JsonObject = Field(default_factory=dict)
    timestamp: str | None = None

    @cached_property
    def content(self) -> str:
        return self.model_dump_json(by_alias=True, exclude_unset=True)

    @model_validator(mode="after")
    def check_size(self) -> Self:
        if len(self.content) > INPUT_LIMIT:
            raise ValueError("A2UI 动作数据过长")
        return self


class NativePage(StrEnum):
    VERIFICATION = "verification"
    PRIVATE_CHAT = "privateChat"
    TASK_DRAFTS = "taskDrafts"
    TASK_DETAIL = "taskDetail"
    FULFILLMENT_DETAIL = "fulfillmentDetail"


class NavigationArgs(ApiModel, extra="allow"):
    page: NativePage


class NavigateNative(ApiInput):
    call: Literal["navigateNative"]
    args: NavigationArgs


class Toggle(ApiInput):
    call: Literal["toggle"]
    args: JsonObject = Field(default_factory=dict)


class CampusComponent(ApiInput):
    id: Identifier


class Badge(CampusComponent):
    component: Literal["Badge"]
    text: str | DataBinding
    variant: str | DataBinding | None = None


class Markdown(CampusComponent):
    component: Literal["Markdown"]
    text: str | DataBinding


class AlertBanner(CampusComponent):
    component: Literal["AlertBanner"]
    text: str | DataBinding
    title: str | DataBinding | None = None
    variant: str | DataBinding | None = None


class TaskDraftEditor(CampusComponent):
    component: Literal["TaskDraftEditor"]
    draft_id: PositiveId | DataBinding | None = None
    draft_version: PositiveId | DataBinding | None = None
    fields: DraftFields | DataBinding | None = None
    missing_required_fields: list[str] | DataBinding | None = None


class TaskCard(CampusComponent, TaskProgress[DataBinding], TaskFields[DataBinding]):
    component: Literal["TaskCard"]
    task_id: PositiveId | DataBinding
    title: str | DataBinding


class TaskListItem(TaskSummary, extra="allow"):
    task_id: PositiveId | None = None

    @model_validator(mode="after")
    def task_reference(self) -> Self:
        # Business list results use id and component rows may use taskId.
        if self.id is None and self.task_id is None:
            raise ValueError("Missing task list identifier")
        if self.id is not None and self.task_id not in (None, self.id):
            raise ValueError("Inconsistent task list identifiers")
        return self


class TaskList(CampusComponent):
    component: Literal["TaskList"]
    items: list[TaskListItem] | DataBinding
    match_reasons: list[str] | DataBinding | None = None
    total: StrictInt | DataBinding | None = None
    has_more: StrictBool | DataBinding | None = None
    actions: list[Action] | DataBinding | None = None


class ApplicantComparison(CampusComponent):
    component: Literal["ApplicantComparison"]
    task_id: PositiveId | DataBinding
    applicants: list[Applicant] | DataBinding
    actions: list[Action] | DataBinding | None = None


class UserCreditBadge(CampusComponent, ReviewStats[DataBinding]):
    component: Literal["UserCreditBadge"]
    user_id: PositiveId | DataBinding
    nickname: str | DataBinding
    verified: StrictBool | DataBinding | None = None
    followed_by_current_user: StrictBool | DataBinding | None = None
    mutual_follow: StrictBool | DataBinding | None = None


class FulfillmentTracker(CampusComponent):
    component: Literal["FulfillmentTracker"]
    task_id: PositiveId | DataBinding
    status: TaskDetailViewStatus | DataBinding
    delivery_deadline: str | DataBinding | None = None
    reminder_at: str | DataBinding | None = None
    auto_confirm_at: str | DataBinding | None = None
    route_hint_available: StrictBool | DataBinding | None = None
    proof_id: PositiveId | DataBinding | None = None
    latest_proof: ProofSummary | DataBinding | None = None
    reject_reason: str | DataBinding | None = None
    actions: list[Action] | DataBinding | None = None


CAMPUS_COMPONENTS = (
    Badge,
    Markdown,
    AlertBanner,
    TaskDraftEditor,
    TaskCard,
    TaskList,
    ApplicantComparison,
    UserCreditBadge,
    FulfillmentTracker,
)
