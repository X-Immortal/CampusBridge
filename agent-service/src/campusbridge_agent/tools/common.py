"""Adapt SDK calls and JSON results to LangChain's tool boundary."""

import json
from base64 import b64encode
from datetime import date, datetime
from uuid import UUID

import attrs
from langchain_core.messages import ToolMessage
from langchain_core.tools import StructuredTool
from pydantic import JsonValue
from pydantic.alias_generators import to_camel

from campusbridge_agent.clients.business_api import BusinessApi, Operation
from campusbridge_agent.clients.generated.models import (
    CompletionSubmissionView,
    DisputeView,
    FileView,
    MessageImage,
    MessageView,
    PostDetailView,
)
from campusbridge_agent.clients.generated.operations import (
    AVATAR_FIELDS,
    IMAGE_TOOLS,
    RESOURCE_URIS,
    TASK_SCOPED,
)
from campusbridge_agent.clients.generated.types import File, Unset
from campusbridge_agent.runtime import AgentToolRuntime
from campusbridge_agent.schemas import ToolStatus, business_time, business_timestamp


def _fields(value: object) -> dict[str, object]:
    if not attrs.has(type(value)):
        raise TypeError(f"Unexpected SDK result: {type(value).__name__}")
    return {
        to_camel(key.removesuffix("_")): field
        for key, field in attrs.asdict(value, recurse=False).items()
        if key != "additional_properties" and not isinstance(field, Unset)
    }


def _image(file: FileView, tool: str, **parent: UUID) -> dict[str, object]:
    return {"id": file.id, "uri": IMAGE_TOOLS[tool].uri.format(fileId=file.id, **parent)}


def _wire_value(value: object, task_id: JsonValue) -> object:
    """Serialize declared SDK fields, retaining the 1.0 time zone and file references."""
    if isinstance(value, UUID):
        return str(value)
    if isinstance(value, datetime):
        return business_timestamp(value)
    if isinstance(value, date):
        return value.isoformat()
    if isinstance(value, FileView):
        return {"id": value.id}

    fields = _fields(value)
    if isinstance(value, TASK_SCOPED):
        fields["taskId"] = task_id
    if template := RESOURCE_URIS.get(type(value)):
        fields["uri"] = template.format_map(fields)

    # The same FileView has different owners in posts, submissions and dispute evidence.
    if isinstance(value, PostDetailView):
        fields["images"] = [
            _image(file, "read_post_image", postId=value.post.id) for file in value.images
        ]
    elif isinstance(value, CompletionSubmissionView):
        fields["attachments"] = [
            _image(
                file, "read_completion_image", taskId=value.proof.task_id, proofId=value.proof.id
            )
            for file in value.attachments
        ]
    elif isinstance(value, DisputeView):
        fields["images"] = [
            {**_fields(item), "file": _image(item.file, "read_dispute_image", id=value.dispute.id)}
            for item in value.images
        ]
    elif isinstance(value, MessageView):
        template = IMAGE_TOOLS["read_message_image"].uri
        fields["content"] = [
            {
                "type": "image",
                "fileId": part.file_id,
                "uri": template.format(
                    conversationId=value.conversation_id, messageId=value.id, fileId=part.file_id
                ),
            }
            if isinstance(part, MessageImage)
            else part
            for part in value.content
        ]
    if avatar := AVATAR_FIELDS.get(type(value)):
        url, user_id = avatar
        if fields.get(url):
            fields["avatarUri"] = IMAGE_TOOLS["read_user_avatar"].uri.format(userId=fields[user_id])
    return fields


def result_message(
    call_id: str,
    data: object,
    *,
    status: ToolStatus = ToolStatus.SUCCESS,
    task_id: JsonValue = None,
) -> ToolMessage:
    content = json.dumps(
        data,
        default=lambda value: _wire_value(value, task_id),
        ensure_ascii=False,
        separators=(",", ":"),
    )
    return ToolMessage(content, tool_call_id=call_id, status=status.value)


def business_tool[T](name: str, operation: Operation[T], business: BusinessApi) -> StructuredTool:
    fields = operation.schema["properties"]

    async def invoke(runtime: AgentToolRuntime, **args: JsonValue) -> ToolMessage:
        assert runtime.tool_call_id
        for key, value in args.items():
            if fields[key].get("format") == "date-time" and isinstance(value, str):
                args[key] = business_time(datetime.fromisoformat(value)).isoformat()
            elif isinstance(value, float) and fields[key].get("format") in ("int32", "int64"):
                # JSON Schema accepts 7.0 as an integer. The business API expects 7.
                args[key] = int(value)
        data = await business.call(runtime.context, operation.invoke(business.client, args))
        if isinstance(data, File):
            assert data.mime_type
            image = IMAGE_TOOLS[name]
            receipt = json.dumps(
                {"message": image.receipt, **args, "uri": image.uri.format_map(args)},
                ensure_ascii=False,
            )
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
        return result_message(
            runtime.tool_call_id,
            {"code": "SUCCESS"} if data is None else data,
            task_id=args.get("taskId"),
        )

    return StructuredTool.from_function(
        name=name,
        description=operation.summary,
        args_schema=dict(operation.schema),
        coroutine=invoke,
    )
