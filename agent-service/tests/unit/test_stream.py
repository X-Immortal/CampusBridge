import asyncio
from types import SimpleNamespace

from campusbridge_agent.api import stream


def stream_input():
    return SimpleNamespace(
        context=SimpleNamespace(
            user_id=1, run=SimpleNamespace(stopping=False, write_started=False)
        ),
        input=SimpleNamespace(thread_id="th_1", run_id="run_1"),
        replay=None,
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
