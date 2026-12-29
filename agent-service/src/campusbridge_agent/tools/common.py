import json
from collections.abc import Callable
from dataclasses import dataclass
from datetime import datetime
from enum import StrEnum
from typing import Literal, Protocol

from langchain.tools import ToolRuntime
from langchain_core.messages import ToolMessage
from langchain_core.tools import BaseTool
from pydantic.alias_generators import to_camel

from campusbridge_agent.auth.privacy import strip_credentials
from campusbridge_agent.clients.business_api import BusinessApiError, or_else
from campusbridge_agent.clients.generated.types import Unset
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import JsonObject, business_timestamp

BusinessRuntime = ToolRuntime[AgentRuntimeContext]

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
            result[key] = business_timestamp(value)
        elif isinstance(value, StrEnum):
            result[key] = value.value
        elif isinstance(value, list):
            result[key] = [*value]
        else:
            result[key] = value
    return result


def result_message(
    call_id: str, data: ToolData, *, status: Literal["success", "error"] = "success"
) -> ToolMessage:
    content = json.dumps(data, ensure_ascii=False, separators=(",", ":"))
    return ToolMessage(strip_credentials(content), tool_call_id=call_id, status=status)


def tool_result(runtime: BusinessRuntime, data: ToolData) -> ToolMessage:
    assert runtime.tool_call_id is not None
    return result_message(runtime.tool_call_id, data)


@dataclass(frozen=True)
class BusinessTool:
    tool: BaseTool
    verified_only: bool = False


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
