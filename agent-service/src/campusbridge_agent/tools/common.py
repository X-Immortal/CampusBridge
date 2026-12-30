"""Adapt SDK calls and JSON results to LangChain's tool boundary."""

import json
from base64 import b64encode
from datetime import date, datetime
from typing import Any, Literal

import attrs
from langchain.tools import ToolRuntime
from langchain_core.messages import ToolMessage
from langchain_core.tools import StructuredTool
from pydantic.alias_generators import to_camel

from campusbridge_agent.clients.business_api import BusinessApi, Operation
from campusbridge_agent.clients.generated.models.file_view import FileView
from campusbridge_agent.clients.generated.types import File, Unset
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import business_time, business_timestamp

IMAGE_RECEIPTS = {
    "read_user_avatar": "已查看用户头像",
    "read_message_image": "已查看私聊图片",
    "read_post_image": "已查看帖子图片",
    "read_completion_image": "已查看交付凭证图片",
    "read_dispute_image": "已查看争议举证图片",
}


def _wire_value(value: Any) -> object:
    """Serialize declared SDK fields, retaining the 1.0 time zone and file references."""
    if isinstance(value, datetime):
        return business_timestamp(value)
    if isinstance(value, date):
        return value.isoformat()
    if isinstance(value, FileView):
        return {"id": value.id} if not isinstance(value.id, Unset) else {}
    return {
        to_camel(key.removesuffix("_")): field
        for key, field in attrs.asdict(value, recurse=False).items()
        if key != "additional_properties" and not isinstance(field, Unset)
    }


def result_message(
    call_id: str, data: object, *, status: Literal["success", "error"] = "success"
) -> ToolMessage:
    content = json.dumps(data, default=_wire_value, ensure_ascii=False, separators=(",", ":"))
    return ToolMessage(content, tool_call_id=call_id, status=status)


def business_tool(name: str, operation: Operation, business: BusinessApi) -> StructuredTool:
    fields = operation.schema["properties"]

    async def invoke(runtime: ToolRuntime[AgentRuntimeContext], **args: Any) -> ToolMessage:
        assert runtime.tool_call_id
        for key, value in args.items():
            if fields[key].get("format") == "date-time":
                args[key] = business_time(datetime.fromisoformat(value)).isoformat()
            elif fields[key].get("type") == "integer" and isinstance(value, float):
                # JSON Schema accepts 7.0 as an integer. Path and query parameters need "7".
                args[key] = int(value)
        data = await business.call(runtime.context, operation.invoke(business.client, args))
        if isinstance(data, File):
            assert data.mime_type
            receipt = json.dumps({"message": IMAGE_RECEIPTS[name], **args}, ensure_ascii=False)
            return ToolMessage(
                content_blocks=[
                    {"type": "text", "text": receipt},
                    {
                        "type": "image",
                        "mime_type": data.mime_type,
                        "base64": b64encode(data.payload.read()).decode("ascii"),
                    },
                ],
                tool_call_id=runtime.tool_call_id,
            )
        return result_message(runtime.tool_call_id, {"code": "SUCCESS"} if data is None else data)

    return StructuredTool.from_function(
        name=name, description=operation.summary, args_schema=operation.schema, coroutine=invoke
    )
