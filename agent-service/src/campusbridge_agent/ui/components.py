"""A2UI components and the allowed client actions."""

from enum import StrEnum
from functools import cached_property
from typing import Annotated, Literal, Self

from a2ui.core.basic_catalog import v0_9 as basic
from pydantic import (
    Field,
    JsonValue,
    StrictBool,
    StrictInt,
    StringConstraints,
    model_validator,
)

from campusbridge_agent.clients.drafts import BusinessDraftFields
from campusbridge_agent.clients.generated.models.task_detail_view_status import TaskDetailViewStatus
from campusbridge_agent.clients.views import (
    Applicant,
    FulfillmentSummary,
    ProofSummary,
    ReviewStats,
    TaskFields,
    TaskProgress,
    TaskSummary,
)
from campusbridge_agent.schemas import (
    INPUT_LIMIT,
    ApiInput,
    ApiModel,
    Identifier,
    JsonObject,
    PositiveId,
    ViewedRecords,
)

Pointer = Annotated[str, StringConstraints(pattern=r"^(?:/(?:[^~]|~[01])*)?$", max_length=300)]


class Binding(ApiInput):
    path: Pointer


class EventContext(ViewedRecords, extra="allow"):
    """Business references and component-specific JSON sent back with the action."""

    __pydantic_extra__: dict[str, JsonValue] = Field(init=False)  # pyright: ignore[reportIncompatibleVariableOverride]

    @model_validator(mode="after")
    def unique_references(self) -> Self:
        # An alias and its Python name together would leave the latter in the extra data.
        if self.model_extra and self.model_extra.keys() & type(self).model_fields.keys():
            raise ValueError("Duplicate action reference")
        return self


class Event(ApiInput):
    name: Identifier
    context: EventContext = Field(default_factory=EventContext)


class UserAction(Event):
    surface_id: Identifier
    source_component_id: Identifier

    @cached_property
    def content(self) -> str:
        return self.model_dump_json(by_alias=True, exclude_unset=True)

    @model_validator(mode="after")
    def check_size(self) -> Self:
        if len(self.content) > INPUT_LIMIT:
            raise ValueError("A2UI 动作数据过长")
        return self


class EventAction(ApiInput):
    event: Event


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


class LocalAction(ApiInput):
    function_call: Annotated[Toggle | NavigateNative, Field(discriminator="call")]


Action = EventAction | LocalAction
ActionList = list[Action]


class Node(ApiInput):
    id: Identifier


class Badge(Node):
    component: Literal["Badge"]
    text: str | Binding
    variant: str | Binding | None = None


class Markdown(Node):
    component: Literal["Markdown"]
    text: str | Binding


class AlertBanner(Node):
    component: Literal["AlertBanner"]
    text: str | Binding
    title: str | Binding | None = None
    variant: str | Binding | None = None


class TaskDraftEditor(Node):
    component: Literal["TaskDraftEditor"]
    draft_id: PositiveId | Binding | None = None
    draft_version: PositiveId | Binding | None = None
    fields: BusinessDraftFields | Binding | None = None
    missing_required_fields: list[str] | Binding | None = None


class TaskCard(Node, TaskProgress[Binding], TaskFields[Binding]):
    component: Literal["TaskCard"]
    task_id: PositiveId | Binding
    title: str | Binding


class TaskListItem(TaskSummary, FulfillmentSummary):
    task_id: PositiveId | None = None

    @model_validator(mode="after")
    def task_reference(self) -> Self:
        # Business list results use id and component rows may use taskId.
        if self.id is None and self.task_id is None:
            raise ValueError("Missing task list identifier")
        if self.id is not None and self.task_id not in (None, self.id):
            raise ValueError("Inconsistent task list identifiers")
        return self


class TaskList(Node):
    component: Literal["TaskList"]
    items: list[TaskListItem] | Binding
    match_reasons: list[str] | Binding | None = None
    total: StrictInt | Binding | None = None
    has_more: StrictBool | Binding | None = None
    actions: ActionList | Binding | None = None


class ApplicantComparison(Node):
    component: Literal["ApplicantComparison"]
    task_id: PositiveId | Binding
    applicants: list[Applicant] | Binding
    actions: ActionList | Binding | None = None


class UserCreditBadge(Node, ReviewStats[Binding]):
    component: Literal["UserCreditBadge"]
    user_id: PositiveId | Binding
    nickname: str | Binding
    verified: StrictBool | Binding | None = None
    followed_by_current_user: StrictBool | Binding | None = None
    mutual_follow: StrictBool | Binding | None = None


class FulfillmentTracker(Node):
    component: Literal["FulfillmentTracker"]
    task_id: PositiveId | Binding
    status: TaskDetailViewStatus | Binding
    delivery_deadline: str | Binding | None = None
    reminder_at: str | Binding | None = None
    auto_confirm_at: str | Binding | None = None
    route_hint_available: StrictBool | Binding | None = None
    proof_id: PositiveId | Binding | None = None
    latest_proof: ProofSummary | Binding | None = None
    reject_reason: str | Binding | None = None
    actions: ActionList | Binding | None = None


BusinessComponent = (
    Badge
    | Markdown
    | AlertBanner
    | TaskDraftEditor
    | TaskCard
    | TaskList
    | ApplicantComparison
    | UserCreditBadge
    | FulfillmentTracker
)
BasicComponent = (
    basic.ColumnComponent
    | basic.RowComponent
    | basic.CardComponent
    | basic.ListComponent
    | basic.TabsComponent
    | basic.DividerComponent
    | basic.TextComponent
    | basic.IconComponent
    | basic.ImageComponent
    | basic.TextFieldComponent
    | basic.CheckBoxComponent
    | basic.ChoicePickerComponent
    | basic.DateTimeInputComponent
    | basic.SliderComponent
    | basic.ButtonComponent
)
Component = Annotated[BasicComponent | BusinessComponent, Field(discriminator="component")]
type ComponentList[T] = Annotated[list[T], Field(min_length=1, max_length=50)]
