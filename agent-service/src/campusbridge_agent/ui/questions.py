"""Pause the tool call until the user answers or skips its questions."""

import json
from datetime import UTC, datetime

from langchain.tools import tool
from langchain_core.messages import ToolMessage
from langchain_core.tools import ToolException
from langgraph.types import Command, interrupt

from campusbridge_agent.messages import (
    INTERRUPT_VALUE,
    AskUserRequest,
    MessageMetadata,
    QuestionCard,
    Questions,
)
from campusbridge_agent.runtime import AgentToolRuntime


@tool
async def ask_user(
    questions: Questions,
    runtime: AgentToolRuntime,
) -> Command[str]:
    """需要用户补充关键信息时提问并等待答复。每题有 id 和 prompt，可给 options、multiple 和 allowFreeText。"""
    if len({question.id for question in questions}) != len(questions):
        raise ToolException("问题编号重复")
    assert runtime.tool_call_id and runtime.execution_info
    origin = runtime.state["messages"][-1]
    card = QuestionCard(
        question_id=f"q_{runtime.execution_info.task_id}",
        questions=questions,
        created_at=MessageMetadata.of(origin).created_at or datetime.now(UTC).isoformat(),
    )
    request = AskUserRequest(
        type="ask_user",
        tool_call_id=runtime.tool_call_id,
        response_metadata={"question": card, "questionId": card.question_id},
    )
    response = interrupt(INTERRUPT_VALUE.dump_python(request, mode="json", by_alias=True))
    metadata = MessageMetadata(
        question=card, question_id=card.question_id, user_reply=response is not None
    )
    if response is None:
        response = {"skipped": True}
    message = ToolMessage(
        json.dumps(response, ensure_ascii=False),
        tool_call_id=runtime.tool_call_id,
        response_metadata=metadata.timestamped(),
    )
    return Command(update={"messages": [message]})


ask_user.handle_tool_error = True
