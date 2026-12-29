"""A2UI components and the allowed client actions."""

from enum import StrEnum
from functools import cached_property
from typing import Annotated, Literal, Self

from pydantic import (
    Field,
    JsonValue,
    StrictBool,
    StrictFloat,
    StrictInt,
    StringConstraints,
    field_validator,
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

    def child_ids(self) -> list[str]:
        return []


class Container(Node):
    children: list[Identifier]

    def child_ids(self) -> list[str]:
        return self.children


class Stack(Container):
    component: Literal["Column", "Row"]
    align: str | Binding | None = None
    justify: str | Binding | None = None


class Wrapper(Node):
    child: Identifier

    def child_ids(self) -> list[str]:
        return [self.child]


class Card(Wrapper):
    component: Literal["Card"]


class ItemList(Container):
    component: Literal["List"]
    direction: str | Binding | None = None


class Tabs(Container):
    component: Literal["Tabs"]
    children: list[Identifier] = Field(default_factory=list)
    tabs: list[JsonValue] | Binding | None = None


class Divider(Node):
    component: Literal["Divider"]
    axis: str | Binding | None = None


class Text(Node):
    component: Literal["Text", "Badge"]
    text: str | Binding
    variant: str | Binding | None = None


class Icon(Node):
    component: Literal["Icon"]
    name: str | Binding


class Image(Node):
    component: Literal["Image"]
    url: str | Binding
    alt: str | Binding | None = None
    fit: str | Binding | None = None
    variant: str | Binding | None = None


class Markdown(Node):
    component: Literal["Markdown"]
    text: str | Binding


class AlertBanner(Node):
    component: Literal["AlertBanner"]
    text: str | Binding
    title: str | Binding | None = None
    variant: str | Binding | None = None


class FormField(Node):
    label: str | Binding | None = None


class TextField(FormField):
    component: Literal["TextField"]
    value: str | Binding | None = None
    variant: str | Binding | None = None
    validation: Binding | JsonObject | None = None

    @field_validator("validation", mode="before")
    @classmethod
    def validation_binding(cls, value: object) -> object:
        # The open JSON form must not swallow an invalid binding.
        if isinstance(value, dict) and "path" in value:
            return Binding.model_validate(value)
        return value


class CheckBox(FormField):
    component: Literal["CheckBox"]
    value: StrictBool | Binding | None = None


class ChoicePicker(FormField):
    component: Literal["ChoicePicker"]
    options: list[JsonValue] | Binding | None = None
    value: list[JsonValue] | Binding | None = None
    variant: str | Binding | None = None


class DateTimeInput(FormField):
    component: Literal["DateTimeInput"]
    value: str | Binding | None = None
    enable_date: StrictBool | Binding | None = None
    enable_time: StrictBool | Binding | None = None


class Slider(FormField):
    component: Literal["Slider"]
    value: StrictFloat | Binding | None = None
    min: StrictFloat | Binding | None = None
    max: StrictFloat | Binding | None = None
    step: StrictFloat | Binding | None = None


class Button(Wrapper):
    component: Literal["Button"]
    action: Action
    variant: str | Binding | None = None
    primary: StrictBool | Binding | None = None


class TaskDraftEditor(Node):
    component: Literal["TaskDraftEditor"]
    draft_id: PositiveId | Binding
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


class SummaryRow(ApiInput):
    key: str
    value: JsonValue


class ApprovalConfirmPanel(Node):
    component: Literal["ApprovalConfirmPanel"]
    interrupt_id: str | Binding
    approval_id: str | Binding
    action_title: str | Binding
    summary_rows: list[SummaryRow] | Binding
    risk_notice: str | Binding


# Only the approval flow can create confirmation panels.
AgentComponent = Annotated[
    Stack
    | Card
    | ItemList
    | Tabs
    | Divider
    | Text
    | Icon
    | Image
    | Markdown
    | AlertBanner
    | TextField
    | CheckBox
    | ChoicePicker
    | DateTimeInput
    | Slider
    | Button
    | TaskDraftEditor
    | TaskCard
    | TaskList
    | ApplicantComparison
    | UserCreditBadge
    | FulfillmentTracker,
    Field(discriminator="component"),
]
Component = Annotated[AgentComponent | ApprovalConfirmPanel, Field(discriminator="component")]
type ComponentList[T] = Annotated[list[T], Field(min_length=1, max_length=50)]
