import json

import pytest
from langchain_core.messages import HumanMessage, ToolMessage
from langgraph.types import Interrupt
from support import business_id

from campusbridge_agent.memory.extraction import dialogue
from campusbridge_agent.messages import MessageContext, MessageMetadata, interrupt_value
from campusbridge_agent.threads import initial_title
from campusbridge_agent.ui.timeline import FormReply, MessageItem, conversation_item

TIMESTAMP = "2026-12-12T09:20:00+00:00"
CARD = {
    "questionId": "q_site",
    "createdAt": TIMESTAMP,
    "questions": [
        {"id": "site", "prompt": "校区", "options": [], "multiple": False, "allowFreeText": True}
    ],
}


def test_saved_input_retains_context_and_keeps_provider_fields_out_of_model_header():
    context = {
        "createdAt": TIMESTAMP,
        "verified": False,
        "canvases": {"draft": {"revision": 2, "data": {"campus": None}}},
    }
    stored = {**context, "steer": True, "questionId": "q_site", "answer": "仙林"}
    message = HumanMessage("用户答复", response_metadata={**stored, "provider_field": "extra"})
    assert MessageMetadata.of(message).wire() == stored
    assert MessageContext.of(message).wire() == context
    assert message.response_metadata["provider_field"] == "extra"


@pytest.mark.parametrize("answer", ["仙林", {"site": "仙林"}])
def test_saved_answers_share_timeline_semantics(answer):
    sync = ToolMessage(
        json.dumps(answer),
        tool_call_id="ask",
        response_metadata={"question": CARD, "questionId": "q_site", "userReply": True},
    )
    asynchronous = HumanMessage(
        "用户答复", response_metadata={"questionId": "q_site", "answer": answer}
    )
    for message in (sync, asynchronous):
        meta = MessageMetadata.of(message)
        item = conversation_item(message, meta)
        assert isinstance(item, (MessageItem, FormReply)) and item.question_id == "q_site"
        if isinstance(answer, str):
            assert isinstance(item, MessageItem) and item.content == answer
        else:
            assert isinstance(item, FormReply) and item.payload == answer
    assert json.loads(dialogue([sync], None)[0]["content"]) == {
        "questions": CARD["questions"],
        "answer": answer,
    }


def test_saved_question_interrupt_and_cancelled_reply_keep_their_wire_fields():
    data = {"question": CARD, "questionId": "q_site"}
    pending = Interrupt(
        value={"type": "ask_user", "tool_call_id": "ask", "response_metadata": data},
        id="pending",
    )
    value = interrupt_value(pending)
    assert value["type"] == "ask_user"
    assert value["response_metadata"]["question"].question_id == "q_site"
    cancelled = ToolMessage(
        "null", tool_call_id="ask", response_metadata={**data, "userReply": False}
    )
    meta = MessageMetadata.of(cancelled)
    assert meta.reply(cancelled) is None
    assert meta.wire() == cancelled.response_metadata
    assert dialogue([cancelled], None) == []


@pytest.mark.parametrize(
    ("text", "title"),
    [
        (f"[](cb://post/{business_id(28)})", "帖子"),
        (
            f"比较[甲](cb://task/{business_id(2)}?version=3)和[](cb://proof/{business_id(4)}/{business_id(2)})",
            "比较甲和交付凭证",
        ),
        (rf"[林\[一\]](cb://user/{business_id(5)})", "林[一]"),
        ("[无效](cb://task/0)", "[无效](cb://task/0)"),
        (f"[回复](cb://reply/{business_id(1)})", f"[回复](cb://reply/{business_id(1)})"),
    ],
)
def test_initial_title_uses_reference_labels(text: str, title: str):
    assert initial_title(HumanMessage(text)) == title
