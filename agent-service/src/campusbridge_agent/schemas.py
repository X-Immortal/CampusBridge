from datetime import datetime
from enum import StrEnum
from typing import Annotated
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
)
from pydantic.alias_generators import to_camel


class ToolStatus(StrEnum):
    SUCCESS = "success"
    ERROR = "error"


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
    memory_enabled: StrictBool = True


INPUT_LIMIT = 8_000
UUID_PATTERN = r"[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"
ResourceId = Annotated[str, StringConstraints(pattern=rf"^{UUID_PATTERN}$")]
Identifier = Annotated[str, StringConstraints(pattern=r"^[A-Za-z0-9_-]{1,80}$")]
PositiveVersion = Annotated[int, Field(gt=0, lt=2**63, strict=True)]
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


type JsonObject = dict[str, JsonValue]
