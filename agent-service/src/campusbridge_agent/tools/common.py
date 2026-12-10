import json
from dataclasses import dataclass
from typing import Annotated, Any

from langchain_core.messages import ToolMessage
from langgraph.types import Command
from pydantic import StringConstraints

from campusbridge_agent.auth.privacy import strip_credentials

Text300 = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=300)]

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


def project(value: dict | None, *keys: str) -> dict:
    return {key: value[key] for key in keys if value and key in value}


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
    """Keep structured business results within a conservative byte budget for the model."""
    value = clipped(value)

    def encode(data):
        return json.dumps(data, ensure_ascii=False, separators=(",", ":"))

    def shorten(data, limit):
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
    # Preserve identity fields and whole items when a dense page exceeds the budget.
    data = shorten(value, 40)
    if isinstance(data, list):
        while len(encode(data).encode()) > 2000:
            data.pop()
    elif isinstance(data, dict):
        candidates = [items for items in data.values() if isinstance(items, list) and items]
        while candidates and len(encode(data).encode()) > 2000:
            longest = max(candidates, key=lambda items: len(encode(items)))
            longest.pop()
            if not longest:
                candidates.remove(longest)
        data["outputTruncated"] = True
    compact = encode(data)
    return compact if len(compact.encode()) <= 2000 else encode({"outputTruncated": True})


def tool_result(runtime, data, **updates) -> Command:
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
    locked_params: dict
    summary: dict
    risk_summary: str


def paged(data: dict, project_item, *, size: int = 10) -> dict:
    return clipped(
        {
            **project(data, "total", "page", "size", "hasMore"),
            "items": [project_item(item) for item in data.get("items", [])[:size]],
        }
    )
