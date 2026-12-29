from datetime import datetime
from typing import Annotated, Self, TypedDict

from pydantic import (
    AwareDatetime,
    BaseModel,
    BeforeValidator,
    ConfigDict,
    Field,
    JsonValue,
    StrictBool,
    StringConstraints,
    model_validator,
)
from pydantic.alias_generators import to_camel


class ApiModel(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)


class PageResult[T](ApiModel):
    items: list[T]
    page: int
    size: int
    has_more: bool


class ApiInput(ApiModel):
    model_config = ConfigDict(extra="forbid")


class AssistantSettings(ApiInput):
    model_config = ConfigDict(frozen=True)
    confirm_important_actions: StrictBool = True
    memory_enabled: StrictBool = True


INPUT_LIMIT = 8_000
Identifier = Annotated[str, StringConstraints(pattern=r"^[A-Za-z0-9_-]{1,80}$")]
PositiveId = Annotated[int, Field(gt=0, lt=2**63, strict=True)]
Reason = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=300)]

Page = Annotated[int, Field(ge=1, le=100_000, strict=True)]
Size = Annotated[int, Field(ge=1, le=10, strict=True)]


def _parse_deadline(value: object) -> datetime:
    if isinstance(value, datetime):
        return value
    if not isinstance(value, str):
        raise ValueError("请填写带时区的日期时间")
    return datetime.fromisoformat(value)


Deadline = Annotated[AwareDatetime, BeforeValidator(_parse_deadline)]


class ThreadReferences(ApiModel):
    """Object references from a native view or the previous conversation turn."""

    draft_id: PositiveId | None = None
    draft_version: PositiveId | None = None
    task_id: PositiveId | None = None
    terms_version: PositiveId | None = None
    proof_id: PositiveId | None = None

    @model_validator(mode="after")
    def check_references(self) -> Self:
        if self.draft_version and not self.draft_id:
            raise ValueError("草稿版本须关联草稿编号")
        if (self.proof_id or self.terms_version) and not self.task_id:
            raise ValueError("凭证和约定版本须关联任务编号")
        return self

    def with_fallback(
        self, fallback: "ThreadReferences", *, resume: bool = False
    ) -> "ThreadReferences":
        """A clarification may add a first lookup, but cannot rebase a draft edit."""
        same_task = self.task_id in (None, fallback.task_id)
        inherit_draft = self.draft_id is None or (not resume and self.draft_id == fallback.draft_id)
        return ThreadReferences(
            task_id=self.task_id or fallback.task_id,
            terms_version=self.terms_version or (fallback.terms_version if same_task else None),
            proof_id=self.proof_id or (fallback.proof_id if same_task else None),
            draft_id=self.draft_id or fallback.draft_id,
            draft_version=self.draft_version or (fallback.draft_version if inherit_draft else None),
        )


class ViewedRecords(ThreadReferences):
    application_id: PositiveId | None = None
    negotiation_id: PositiveId | None = None


type JsonObject = dict[str, JsonValue]


class ApprovalReference(ApiModel):
    """Business data read during preparation and needed again at execution."""

    model_config = ConfigDict(frozen=True)

    def payload(self) -> JsonObject:
        return self.model_dump(mode="json", by_alias=True, exclude_unset=True)


class PendingApproval(TypedDict):
    execution_key: str
    requires_confirmation: bool
    approval_id: str
    action_name: str
    action_title: str
    tool_call_id: str
    locked_params: JsonObject
    param_digest: str
    risk_summary: str
    created_at: str
