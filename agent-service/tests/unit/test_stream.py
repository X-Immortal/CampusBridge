from unittest.mock import Mock

from langchain_core.messages import AIMessage, AIMessageChunk
from langchain_core.messages.ai import UsageMetadata
from langchain_core.runnables.schema import EventData, StandardStreamEvent
from langgraph.constants import TAG_NOSTREAM
from support import JWT_SECRET, access_token

from campusbridge_agent.auth import authenticate
from campusbridge_agent.ui.adapter import CampusUiAgent


async def test_no_stream_model_events_only_contribute_usage():
    adapter = CampusUiAgent(
        Mock(config={}, nodes={}), authenticate(access_token(), JWT_SECRET, "test")
    )
    adapter.active_run = {"id": "conversation"}
    usage: UsageMetadata = {"input_tokens": 10, "output_tokens": 3, "total_tokens": 13}
    for run_id, streamed, end in (
        ("one", True, True),
        ("two", False, True),
        ("three", True, False),
        ("four", False, False),
    ):
        chunk = AIMessageChunk(
            content="内部说明",
            usage_metadata=usage if streamed else None,
            additional_kwargs={"reasoning_content": "内部推理"},
            tool_call_chunks=[{"id": "internal", "name": "lookup", "args": "{}", "index": 0}],
        )
        events: list[tuple[str, EventData]] = [
            ("start", {}),
            ("stream", {"chunk": chunk}),
            (
                "end",
                {
                    "output": AIMessage(
                        "内部说明", usage_metadata=usage if end else None
                    ).model_dump()
                },
            ),
        ]
        for kind, data in events:
            event = StandardStreamEvent(
                name="internal",
                event=f"on_chat_model_{kind}",
                run_id=run_id,
                parent_ids=[],
                tags=[TAG_NOSTREAM],
                data=data,
            )
            assert [item async for item in adapter._handle_single_event(event, {})] == []
    totals = adapter._collect_run_usage()
    assert totals
    (total,) = totals
    assert (total.input_tokens, total.output_tokens) == (30, 9)
