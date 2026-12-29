import json
from collections.abc import Awaitable, Callable
from dataclasses import dataclass
from datetime import datetime
from enum import StrEnum
from typing import Concatenate, Literal, Protocol, Unpack

from langchain_core.messages import ToolMessage
from langchain_core.tools import BaseTool
from langgraph.types import Command
from pydantic import JsonValue
from pydantic.alias_generators import to_camel

from campusbridge_agent.auth.privacy import strip_credentials
from campusbridge_agent.clients.business_api import BusinessApiError, or_else
from campusbridge_agent.clients.generated.types import Unset
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import ApprovalReference, JsonObject
from campusbridge_agent.tools.state import (
    BusinessRuntime,
    ToolState,
    ToolUpdates,
)

PRIVATE_KEYS = {
    "email",
    "realname",
    "studentnumber",
    "maskedstudentnumber",
    "routehint",
    "refreshtoken",
    "accesstoken",
    "bearertoken",
    "authorization",
    "proofimageurls",
    "imageurl",
    "evidenceimages",
    "originalmessage",
}


type ToolData = JsonObject


class PageView[T](Protocol):
    @property
    def items(self) -> list[T] | Unset: ...

    @property
    def page(self) -> int | Unset: ...

    @property
    def size(self) -> int | Unset: ...

    @property
    def total(self) -> int | Unset: ...


def json_fields(
    **values: str | int | float | bool | datetime | list[str] | Unset | None,
) -> ToolData:
    """Project explicitly selected client fields without serializing the rest of the response."""
    result: ToolData = {}
    for name, value in values.items():
        if isinstance(value, Unset):
            continue
        key = to_camel(name)
        if isinstance(value, datetime):
            result[key] = value.isoformat()
        elif isinstance(value, StrEnum):
            result[key] = value.value
        elif isinstance(value, list):
            result[key] = [*value]
        else:
            result[key] = value
    return result


def clipped(value: JsonValue) -> JsonValue:
    if isinstance(value, dict):
        return {
            key: clipped(item)
            for key, item in value.items()
            if key.replace("_", "").lower() not in PRIVATE_KEYS
        }
    if isinstance(value, list):
        return [clipped(item) for item in value[:10]]
    if isinstance(value, str):
        return strip_credentials(value[:400])
    return value


def model_output(value: JsonValue) -> str:
    """Keep structured business results compact for the model."""

    def encode(data: JsonValue) -> str:
        return json.dumps(data, ensure_ascii=False, separators=(",", ":"))

    def shorten(data: JsonValue, limit: int) -> JsonValue:
        if isinstance(data, str):
            return data if len(data) <= limit else data[:limit] + "…"
        if isinstance(data, list):
            return [shorten(item, limit) for item in data]
        if isinstance(data, dict):
            return {key: shorten(item, limit) for key, item in data.items()}
        return data

    payload = encode(value)
    for limit in (160, 80, 40):
        if len(payload.encode()) <= 2000:
            return payload
        payload = encode(shorten(value, limit))
    # Page boundaries belong to the business API. Keep every row even for dense pages.
    return payload


def result_message(
    call_id: str,
    data: ToolData,
    *,
    status: Literal["success", "error"] = "success",
    include_result: bool = False,
) -> ToolMessage:
    safe = clipped(data)
    return ToolMessage(
        model_output(safe),
        tool_call_id=call_id,
        status=status,
        artifact=safe if include_result else None,
    )


def tool_result(
    runtime: BusinessRuntime, data: ToolData, **updates: Unpack[ToolUpdates]
) -> Command[str]:
    call_id = runtime.tool_call_id
    assert call_id is not None
    writing = call_id in runtime.state.get("prepared_writes", {})
    message = result_message(call_id, data, include_result=writing)
    return Command(update={**updates, "messages": [message]})


@dataclass(frozen=True)
class PreparedWrite:
    action_title: str
    details: JsonObject
    risk_summary: str
    reference: ApprovalReference | None = None

    def locked_params(self) -> JsonObject:
        if self.reference is None:
            return self.details
        return self.details | self.reference.payload()


type Preflight = Callable[
    Concatenate[AgentRuntimeContext, ToolState, ...], Awaitable[PreparedWrite]
]


type RestoreApproval = Callable[
    [AgentRuntimeContext, JsonObject], Awaitable[AgentRuntimeContext | None]
]


@dataclass(frozen=True)
class BusinessTool:
    tool: BaseTool
    prepare: Preflight | None = None
    verified_only: bool = False
    restore: RestoreApproval | None = None
    direct_write: str | None = None


def paged[T](data: PageView[T], project_item: Callable[[T], ToolData], *, size: int) -> ToolData:
    result = json_fields(total=data.total, page=data.page, size=data.size)
    if (
        not isinstance(data.total, Unset)
        and not isinstance(data.page, Unset)
        and not isinstance(data.size, Unset)
    ):
        result["hasMore"] = data.page * data.size < data.total
    result["items"] = [project_item(item) for item in or_else(data.items, [])[:size]]
    return result


def task_page[T](
    task_id: int, rows: list[T], page: int, size: int, project_item: Callable[[T], ToolData]
) -> ToolData:
    start = (page - 1) * size
    return {
        "taskId": task_id,
        "page": page,
        "size": size,
        "total": len(rows),
        "hasMore": start + size < len(rows),
        "items": [project_item(row) for row in rows[start : start + size]],
    }


def invalid(message: str) -> BusinessApiError:
    return BusinessApiError(AgentErrorCode.VALIDATION_FAILED, message)


def require_verified(context: AgentRuntimeContext) -> None:
    if not context.verified:
        raise BusinessApiError(
            AgentErrorCode.ACCESS_DENIED, "请先完成实名认证，已通过审核时请刷新登录资格"
        )


def confirm(title: str, risk: str) -> Preflight:
    async def prepare(
        context: AgentRuntimeContext, state: ToolState, **args: JsonValue
    ) -> PreparedWrite:
        return PreparedWrite(
            title, {to_camel(k): v for k, v in args.items() if v is not None}, risk
        )

    return prepare
