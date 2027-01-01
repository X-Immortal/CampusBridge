"""Client-facing results shared by AG-UI and the conversation timeline."""

from langchain_core.messages import ToolMessage

from campusbridge_agent.clients.generated.operations import OPERATIONS
from campusbridge_agent.schemas import JsonObject, ToolStatus
from campusbridge_agent.skills.catalog import FILE_TOOLS


def tool_arguments(name: str, args: JsonObject) -> JsonObject:
    return args if name in OPERATIONS or name in FILE_TOOLS else {}


def tool_receipt(message: ToolMessage, *, fallback_name: str = "") -> str:
    name = message.name or fallback_name
    if name not in FILE_TOOLS:
        # The card, editor or user's answer already carries the content.
        if message.status == ToolStatus.SUCCESS and name not in OPERATIONS:
            return "{}"
        return message.text
    if message.status == ToolStatus.ERROR:
        return message.text.partition("\n")[0][:200] or "读取资料失败"
    if name == "read_file":
        return (
            "已查看历史图片"
            if message.additional_kwargs.get("read_file_media_type")
            else "已阅读文件"
        )
    if message.text.startswith(("No files found", "No matches found")):
        return "未找到匹配内容"
    return {"ls": "已查看目录", "glob": "已找到匹配文件", "grep": "已找到匹配内容"}[name]
