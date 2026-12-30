import asyncio
from types import SimpleNamespace

from langchain_core.messages import AIMessage, AIMessageChunk
from langgraph.constants import TAG_NOSTREAM

from campusbridge_agent.api import stream
from campusbridge_agent.ui.adapter import CampusUiAgent


async def test_no_stream_model_events_only_contribute_usage():
    adapter = CampusUiAgent(SimpleNamespace(config={}, nodes={}), None)
    adapter.active_run = {"id": "conversation"}
    usage = {"input_tokens": 10, "output_tokens": 3, "total_tokens": 13}
    for run_id, streamed, end in (
        ("one", True, True),
        ("two", False, True),
        ("three", True, False),
        ("four", False, False),
    ):
        base = {"run_id": run_id, "tags": [TAG_NOSTREAM], "metadata": {}}
        chunk = AIMessageChunk(
            "内部说明",
            usage_metadata=usage if streamed else None,
            additional_kwargs={"reasoning_content": "内部推理"},
            tool_call_chunks=[{"id": "internal", "name": "lookup", "args": "{}", "index": 0}],
        )
        for kind, data in [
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
        ]:
            event = dict(base, event=f"on_chat_model_{kind}", data=data)
            assert [item async for item in adapter._handle_single_event(event, {})] == []
    (total,) = adapter._collect_run_usage()
    assert (total.input_tokens, total.output_tokens) == (30, 9)


def stream_input():
    return SimpleNamespace(
        context=SimpleNamespace(
            user_id=1, run=SimpleNamespace(stopping=False, write_started=False)
        ),
        input=SimpleNamespace(thread_id="th_1", run_id="run_1"),
    )


async def test_completed_stream_drains_buffered_events(monkeypatch):
    async def produce(services, run, encoder, outgoing):
        for i in range(45):
            await outgoing.send(str(i))

    monkeypatch.setattr(stream, "produce_events", produce)
    services = SimpleNamespace(runs={})
    async with asyncio.timeout(3):
        items = [event async for event in stream.stream_events(services, stream_input(), "")]
    assert items == list(map(str, range(45)))
    assert not services.runs


async def test_disconnected_consumer_cancels_producer_with_full_buffer(monkeypatch):
    waiting = asyncio.Event()
    stopped = asyncio.Event()

    async def produce(services, run, encoder, outgoing):
        try:
            await outgoing.send("start")
            index = 0
            while True:
                if index == 16:
                    waiting.set()
                await outgoing.send(str(index))
                index += 1
        finally:
            stopped.set()

    monkeypatch.setattr(stream, "produce_events", produce)
    services = SimpleNamespace(runs={})
    events = stream.stream_events(services, stream_input(), "")
    async with asyncio.timeout(3):
        assert await anext(events) == "start"
        await waiting.wait()
        await events.aclose()
    assert stopped.is_set() and not services.runs
