from collections.abc import AsyncIterator

from ag_ui.core import BaseEvent
from ag_ui.encoder import EventEncoder
from anyio.streams.memory import MemoryObjectReceiveStream
from fastapi.responses import StreamingResponse
from starlette.types import Receive, Scope, Send


class RunStreamResponse(StreamingResponse):
    media_type = "text/event-stream"

    def __init__(self, events: MemoryObjectReceiveStream[BaseEvent], accept: str) -> None:
        self.events = events
        encoder = EventEncoder(accept)

        async def encode() -> AsyncIterator[str]:
            async for event in events:
                yield encoder.encode(event)

        super().__init__(
            encode(),
            headers={"Cache-Control": "no-store", "X-Accel-Buffering": "no"},
        )

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        with self.events:
            await super().__call__(scope, receive, send)
