"""Question cards are assistant content. Only synchronous questions suspend a tool."""

import json
from datetime import UTC, datetime

from langchain.tools import tool
from langchain_core.callbacks.manager import adispatch_custom_event
from langchain_core.messages import ToolMessage
from langchain_core.tools import ToolException
from langgraph.types import Command, interrupt

from campusbridge_agent.messages import (
    INTERRUPT_VALUE,
    AskUserRequest,
    MessageMetadata,
    QuestionCard,
    QuestionMode,
    Questions,
)
from campusbridge_agent.runtime import AgentToolRuntime


@tool
async def ask_user(
    mode: QuestionMode,
    questions: Questions,
    runtime: AgentToolRuntime,
) -> Command[str]:
    """提问卡片。sync 等待关键答复，async 发出后可继续。每题有 id 和 prompt，可给 options、multiple 和 allowFreeText。"""
    if len({question.id for question in questions}) != len(questions):
        raise ToolException("问题编号重复")
    assert runtime.tool_call_id and runtime.execution_info
    origin = runtime.state["messages"][-1]
    card = QuestionCard(
        question_id=f"q_{runtime.execution_info.task_id}",
        mode=mode,
        questions=questions,
        created_at=MessageMetadata.of(origin).created_at or datetime.now(UTC).isoformat(),
    )
    metadata = MessageMetadata(question=card)
    if mode == QuestionMode.SYNC:
        metadata.question_id = card.question_id
        request = AskUserRequest(
            type="ask_user",
            tool_call_id=runtime.tool_call_id,
            response_metadata={"question": card, "questionId": card.question_id},
        )
        response = interrupt(INTERRUPT_VALUE.dump_python(request, mode="json", by_alias=True))
        metadata.user_reply = response is not None
        if response is None:
            response = {"skipped": True}
    else:
        runtime.context.run.questions[card.question_id] = card
        await adispatch_custom_event("question", card.model_dump(mode="json", by_alias=True))
        response = {"questionId": card.question_id}
    message = ToolMessage(
        json.dumps(response, ensure_ascii=False),
        tool_call_id=runtime.tool_call_id,
        response_metadata=metadata.timestamped(),
    )
    return Command(update={"messages": [message]})


ask_user.handle_tool_error = True
