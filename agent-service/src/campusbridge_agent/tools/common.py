import json
import re
from dataclasses import dataclass
from typing import Any

from langchain_core.messages import ToolMessage
from langgraph.types import Command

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
CREDENTIAL = re.compile(r"(?i)\b(?:Bearer\s+)?eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+")


def strip_credentials(text: str, bearer: str = "") -> str:
    if bearer:
        text = text.replace(bearer, "[credential]")
    return CREDENTIAL.sub("[credential]", text)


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


def tool_result(runtime, data, **updates) -> Command:
    return Command(
        update={
            **updates,
            "messages": [
                ToolMessage(
                    json.dumps(clipped(data), ensure_ascii=False),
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
