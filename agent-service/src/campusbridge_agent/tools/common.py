import json
from collections.abc import Awaitable, Callable
from dataclasses import dataclass
from typing import Any, Protocol, Unpack

from langchain_core.messages import ToolMessage
from langchain_core.tools import BaseTool
from langgraph.types import Command
from pydantic.alias_generators import to_camel

from campusbridge_agent.auth.privacy import strip_credentials
from campusbridge_agent.clients.business_api import BusinessApiError, or_else
from campusbridge_agent.clients.generated.types import Unset
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import ApprovalParams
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


class WireModel(Protocol):
    def to_dict(self) -> dict[str, Any]: ...


class PageView[T](WireModel, Protocol):
    @property
    def items(self) -> list[T] | Unset: ...


def project(value: WireModel | Unset | None, *keys: str) -> dict[str, Any]:
    data = value.to_dict() if value is not None and not isinstance(value, Unset) else {}
    return {key: data[key] for key in keys if key in data}


def clipped(value: Any) -> Any:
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


def model_output(value: Any) -> str:
    """Keep structured business results compact for the model."""
    value = clipped(value)

    def encode(data: Any) -> str:
        return json.dumps(data, ensure_ascii=False, separators=(",", ":"))

    def shorten(data: Any, limit: int) -> Any:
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


def tool_result(runtime: BusinessRuntime, data: Any, **updates: Unpack[ToolUpdates]) -> Command:
    assert runtime.tool_call_id is not None
    return Command(
        update={
            **updates,
            "messages": [
                ToolMessage(
                    model_output(data),
                    tool_call_id=runtime.tool_call_id,
                )
            ],
        }
    )


@dataclass(frozen=True)
class PreparedWrite:
    action_title: str
    locked_params: ApprovalParams
    risk_summary: str

    @classmethod
    def from_args(cls, title: str, args: dict[str, Any], risk: str) -> "PreparedWrite":
        return cls(title, {to_camel(k): v for k, v in args.items()}, risk)


type Preflight = Callable[
    [AgentRuntimeContext, ToolState, dict[str, Any]], Awaitable[PreparedWrite]
]


type RestoreApproval = Callable[
    [AgentRuntimeContext, ApprovalParams], Awaitable[AgentRuntimeContext | None]
]


@dataclass(frozen=True)
class BusinessTool:
    tool: BaseTool
    prepare: Preflight | None = None
    verified_only: bool = False
    restore: RestoreApproval | None = None


def paged[T](
    data: PageView[T], project_item: Callable[[T], dict[str, Any]], *, size: int = 10
) -> dict[str, Any]:
    meta = project(data, "total", "page", "size")
    if {"total", "page", "size"} <= meta.keys():
        meta["hasMore"] = meta["page"] * meta["size"] < meta["total"]
    return clipped(
        {
            **meta,
            "items": [project_item(item) for item in or_else(data.items, [])[:size]],
        }
    )


def invalid(message: str) -> BusinessApiError:
    return BusinessApiError(AgentErrorCode.VALIDATION_FAILED, message)


def check_selected_task(context: AgentRuntimeContext, task_id: int | None) -> None:
    if task_id is not None and context.selection.task_id not in (None, task_id):
        raise invalid("请按用户选中的任务操作")


def require_verified(context: AgentRuntimeContext) -> None:
    if not context.verified:
        raise BusinessApiError(
            AgentErrorCode.ACCESS_DENIED, "请先完成实名认证，已通过审核时请刷新登录资格"
        )


def confirm(title: str, risk: str) -> Preflight:
    async def prepare(
        context: AgentRuntimeContext, state: ToolState, args: dict[str, Any]
    ) -> PreparedWrite:
        return PreparedWrite.from_args(title, args, risk)

    return prepare
