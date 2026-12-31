"""Client-facing results shared by AG-UI and the conversation timeline."""

from langchain_core.messages import ToolMessage

from campusbridge_agent.schemas import ToolStatus
from campusbridge_agent.skills.catalog import FILE_TOOLS


def tool_receipt(message: ToolMessage) -> str:
    name = message.name
    if name not in FILE_TOOLS:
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
