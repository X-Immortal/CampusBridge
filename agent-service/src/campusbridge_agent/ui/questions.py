"""Question cards are assistant content. Only synchronous questions suspend a tool."""

import json
from collections.abc import Iterable
from datetime import UTC, datetime
from enum import StrEnum
from typing import Annotated, Literal, Self

from langchain.tools import tool
from langchain_core.callbacks.manager import adispatch_custom_event
from langchain_core.messages import BaseMessage, ToolMessage
from langchain_core.tools import ToolException
from langgraph.types import Command, interrupt
from pydantic import Field, StrictBool, StringConstraints, model_validator

from campusbridge_agent.harness.state import InterruptReason
from campusbridge_agent.runtime import AgentToolRuntime
from campusbridge_agent.schemas import ApiInput, ApiModel, Identifier, JsonObject

type Answer = str | dict[str, str | list[str]]


class QuestionMode(StrEnum):
    SYNC = "sync"
    ASYNC = "async"


Option = Annotated[str, StringConstraints(min_length=1, max_length=200, strip_whitespace=True)]


class Question(ApiInput):
    id: Identifier
    prompt: str = Field(min_length=1, max_length=500, pattern=r"\S")
    options: list[Option] = Field(default_factory=list, max_length=20)
    multiple: StrictBool = False
    allow_free_text: StrictBool = True

    @model_validator(mode="after")
    def validate_options(self) -> Self:
        if not self.options and not self.allow_free_text:
            raise ValueError("请提供选项或允许填写")
        if len(set(self.options)) != len(self.options):
            raise ValueError("问题选项重复")
        return self


Questions = Annotated[list[Question], Field(min_length=1, max_length=10)]


class QuestionCard(ApiModel):
    question_id: Identifier
    mode: QuestionMode
    questions: Questions
    created_at: str

    def check_answer(self, answer: Answer) -> None:
        if isinstance(answer, str):
            if not answer.strip():
                raise ValueError("请填写答复")
            return
        questions = {q.id: q for q in self.questions}
        if not answer or not answer.keys() <= questions.keys():
            raise ValueError("请按原问题编号填写答复")
        for key, value in answer.items():
            q = questions[key]
            if isinstance(value, list) != q.multiple:
                raise ValueError("请按原问题的单选或多选格式填写")
            values = value if isinstance(value, list) else [value]
            if not values or len(set(values)) != len(values) or any(not v.strip() for v in values):
                raise ValueError("答复为空或重复")
            if not q.allow_free_text and set(values) - set(q.options):
                raise ValueError("请使用原问题提供的选项")


class QuestionAnswer(ApiInput):
    name: Literal["answer"]
    question_id: Identifier
    answer: Answer


def unanswered_questions(messages: Iterable[BaseMessage]) -> dict[str, QuestionCard]:
    cards: dict[str, QuestionCard] = {}
    for message in messages:
        metadata = message.response_metadata
        if raw := metadata.get("question"):
            card = QuestionCard.model_validate(raw)
            if card.mode == QuestionMode.ASYNC:
                cards[card.question_id] = card
        if question_id := metadata.get("questionId"):
            cards.pop(question_id, None)
    return cards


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
        created_at=origin.response_metadata.get("createdAt") or datetime.now(UTC).isoformat(),
    )
    data = card.model_dump(mode="json", by_alias=True)
    metadata: JsonObject = {"question": data}
    if mode == QuestionMode.SYNC:
        metadata["questionId"] = card.question_id
        response = interrupt(
            {
                "type": InterruptReason.ASK_USER.value,
                "response_metadata": metadata,
                "tool_call_id": runtime.tool_call_id,
            }
        )
        metadata["userReply"] = response is not None
    else:
        runtime.context.run.questions[card.question_id] = card
        await adispatch_custom_event("question", data)
        response = {"questionId": card.question_id}
    message = ToolMessage(
        json.dumps(response, ensure_ascii=False),
        tool_call_id=runtime.tool_call_id,
        response_metadata={**metadata, "createdAt": datetime.now(UTC).isoformat()},
    )
    return Command(update={"messages": [message]})


ask_user.handle_tool_error = True
