from datetime import datetime
from typing import Annotated, Self
from zoneinfo import ZoneInfo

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


BUSINESS_ZONE = ZoneInfo("Asia/Shanghai")


def business_timestamp(value: datetime) -> str:
    """Expose the zone of local 1.0 timestamps so the model can resubmit them."""
    if value.tzinfo is None:
        value = value.replace(tzinfo=BUSINESS_ZONE)
    return value.isoformat()


def business_time(value: datetime) -> datetime:
    return value.astimezone(BUSINESS_ZONE).replace(tzinfo=None, microsecond=0)


def _parse_deadline(value: object) -> datetime:
    if isinstance(value, datetime):
        return value
    if not isinstance(value, str):
        raise ValueError("请填写带时区的日期时间")
    return datetime.fromisoformat(value)


Deadline = Annotated[AwareDatetime, BeforeValidator(_parse_deadline)]


class ViewedRecords(ApiInput):
    """Business references attached to a single user message."""

    draft_id: PositiveId | None = None
    draft_version: PositiveId | None = None
    task_id: PositiveId | None = None
    terms_version: PositiveId | None = None
    proof_id: PositiveId | None = None
    application_id: PositiveId | None = None
    negotiation_id: PositiveId | None = None

    @model_validator(mode="after")
    def check_references(self) -> Self:
        if self.draft_version and not self.draft_id:
            raise ValueError("草稿版本须关联草稿编号")
        if (self.proof_id or self.terms_version) and not self.task_id:
            raise ValueError("凭证和约定版本须关联任务编号")
        return self


type JsonObject = dict[str, JsonValue]
