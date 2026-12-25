from datetime import datetime
from typing import Annotated, Self, TypedDict

from pydantic import (
    AwareDatetime,
    BaseModel,
    BeforeValidator,
    ConfigDict,
    Field,
    JsonValue,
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
    approval_id: str
    action_name: str
    action_title: str
    tool_call_id: str
    locked_params: JsonObject
    param_digest: str
    risk_summary: str
    created_at: str
