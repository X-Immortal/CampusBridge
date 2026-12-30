"""Extract only the dialogue added since the last successful Mem0 batch."""

import asyncio
import json
import logging
from collections.abc import Sequence
from datetime import UTC, datetime, timedelta
from typing import Any

from langchain_core.messages import AIMessage, BaseMessage, HumanMessage, ToolMessage
from langgraph.graph.state import CompiledStateGraph
from sqlalchemy import case, or_, select, update

from campusbridge_agent.config import Settings
from campusbridge_agent.harness.state import graph_config
from campusbridge_agent.memory.long_term import MemoryService
from campusbridge_agent.memory.schema import threads
from campusbridge_agent.runtime import AgentRuntimeContext

logger = logging.getLogger(__name__)


def user_text(message: BaseMessage) -> str | None:
    metadata = message.response_metadata
    if isinstance(message, HumanMessage):
        if metadata.get("control") or "userAction" in metadata:
            return None
        value = metadata.get("answer", message.text)
    elif isinstance(message, ToolMessage) and metadata.get("userReply"):
        value = json.loads(message.text)
    else:
        return None
    return value if isinstance(value, str) else None


def dialogue(messages: Sequence[BaseMessage], since: datetime | None) -> list[dict[str, str]]:
    rows = []
    for message in messages:
        meta = message.response_metadata
        timestamp = meta.get("createdAt")
        if since and (not timestamp or datetime.fromisoformat(timestamp) <= since):
            continue
        if isinstance(message, AIMessage):
            role, text = "assistant", message.text
        elif (
            isinstance(message, HumanMessage)
            and not meta.get("control")
            and "userAction" not in meta
        ):
            role, text = "user", message.text
        elif isinstance(message, ToolMessage) and meta.get("userReply"):
            role = "user"
            text = json.dumps(
                {"questions": meta["question"]["questions"], "answer": json.loads(message.text)},
                ensure_ascii=False,
            )
        else:
            continue
        if text.strip():
            rows.append({"role": role, "content": f"[{timestamp}] {text}" if timestamp else text})
    return rows


class MemoryExtraction:
    def __init__(
        self,
        settings: Settings,
        memories: MemoryService,
        graph: CompiledStateGraph[Any, AgentRuntimeContext, Any, Any],
    ) -> None:
        self.memories = memories
        self.engine = memories.accounts.engine
        self.graph = graph
        self.turns = settings.memory_extraction_turns
        self.idle = timedelta(seconds=settings.memory_idle_seconds)
        self.wakeup = asyncio.Event()
        self.closing = False

    async def run(self) -> None:
        while not self.closing:
            self.wakeup.clear()
            try:
                await self.process_due()
            except Exception as exc:
                logger.warning("Memory scheduling failed error_type=%s", type(exc).__name__)
            try:
                await asyncio.wait_for(
                    self.wakeup.wait(), timeout=min(60, self.idle.total_seconds())
                )
            except TimeoutError:
                pass

    def stop(self) -> None:
        self.closing = True
        self.wakeup.set()

    async def process_due(self) -> None:
        c = threads.c
        cutoff = datetime.now(UTC) - self.idle
        due = (
            select(c.thread_id, c.user_id, c.memory_cursor, c.memory_end, c.memory_turns)
            .where(
                c.memory_last_at.is_not(None),
                or_(c.memory_turns >= self.turns, c.memory_last_at <= cutoff),
            )
            .order_by(c.memory_last_at)
        )
        async with self.engine.connect() as conn:
            batches = (await conn.execute(due)).all()
        for batch in batches:
            if self.closing:
                return
            try:
                await self._extract(*batch)
            except Exception as exc:
                logger.warning(
                    "Memory extraction failed thread_id=%s error_type=%s",
                    batch.thread_id,
                    type(exc).__name__,
                )

    async def _extract(
        self, thread_id: str, user_id: int, start: int, end: int, turns: int
    ) -> None:
        accounts = self.memories.accounts
        async with accounts.memory_lock(user_id):
            settings = await accounts.memory(user_id)
            if settings.enabled:
                snapshot = await self.graph.aget_state(graph_config(thread_id))
                messages = snapshot.values["messages"]
                if len(messages) < end:
                    raise RuntimeError("Checkpoint has not reached the recorded batch end")
                rows = dialogue(messages[start:end], settings.since)
                if rows:
                    await self.memories.configured().add(rows, user_id=str(user_id), infer=True)
            # A new turn can finish while the extraction model is running.
            c = threads.c
            done = (
                update(threads)
                .where(c.thread_id == thread_id, c.memory_cursor == start)
                .values(
                    memory_cursor=end,
                    memory_turns=c.memory_turns - turns,
                    memory_last_at=case((c.memory_end == end, None), else_=c.memory_last_at),
                )
            )
            async with self.engine.begin() as conn:
                await conn.execute(done)
