"""Best-effort extraction from the latest conversation turns in LangGraph."""

import asyncio
import json
import logging
from collections.abc import Sequence
from datetime import datetime
from typing import TYPE_CHECKING, NamedTuple
from uuid import UUID

from langchain_core.messages import AIMessage, BaseMessage, HumanMessage, ToolMessage

from campusbridge_agent.config import Settings
from campusbridge_agent.harness.state import graph_config, snapshot_messages
from campusbridge_agent.messages import MessageMetadata
from campusbridge_agent.runtime import AgentGraph, PreparedRun

if TYPE_CHECKING:
    from campusbridge_agent.memory.long_term import MemoryService

logger = logging.getLogger(__name__)

RECENT_TURNS = 6


def dialogue(messages: Sequence[BaseMessage], since: datetime | None) -> list[dict[str, str]]:
    """Keep replies with their questions and stop at the sixth most recent request."""
    rows: list[dict[str, str]] = []
    turns = 0
    for message in reversed(messages):
        meta = MessageMetadata.of(message)
        timestamp = meta.created_at
        if since and (not timestamp or datetime.fromisoformat(timestamp) <= since):
            continue
        if isinstance(message, AIMessage):
            role, text = "assistant", message.text
        elif isinstance(message, HumanMessage) and not meta.control:
            # Forms and image-only requests count as turns even without extractable text.
            role, text = "user", "" if meta.user_action is not None else message.text
        elif isinstance(message, ToolMessage) and meta.user_reply:
            assert meta.question
            role = "user"
            text = json.dumps(
                {
                    "questions": meta.question.model_dump(by_alias=True)["questions"],
                    "answer": meta.reply(message),
                },
                ensure_ascii=False,
            )
        else:
            continue
        if text.strip():
            rows.append({"role": role, "content": f"[{timestamp}] {text}" if timestamp else text})
        if isinstance(message, HumanMessage) and not (meta.question_id or meta.steer):
            turns += 1
            if turns == RECENT_TURNS:
                break
    rows.reverse()
    return rows


class PendingBatch(NamedTuple):
    turns: int
    timer: asyncio.TimerHandle


class MemoryExtraction:
    def __init__(
        self,
        settings: Settings,
        memories: "MemoryService",
        graph: AgentGraph,
        tasks: asyncio.TaskGroup,
    ) -> None:
        self.memories = memories
        self.graph = graph
        self.tasks = tasks
        self.turns = settings.memory_extraction_turns
        self.idle = settings.memory_idle_seconds
        self.pending: dict[tuple[UUID, str], PendingBatch] = {}

    async def on_finish(self, run: PreparedRun) -> None:
        user_id, thread_id = run.context.user_id, run.input.thread_id
        if not await self.memories.enabled(user_id):
            return
        key = user_id, thread_id
        previous = self.pending.pop(key, None)
        if previous:
            previous.timer.cancel()
        turns = (previous.turns if previous else 0) + int(run.starts_turn)
        if turns >= self.turns:
            self.tasks.create_task(self._extract(user_id, thread_id))
        else:
            timer = asyncio.get_running_loop().call_later(self.idle, self._idle, key)
            self.pending[key] = PendingBatch(turns, timer)

    def _idle(self, key: tuple[UUID, str]) -> None:
        self.pending.pop(key)
        self.tasks.create_task(self._extract(*key))

    def discard(self, user_id: UUID) -> None:
        for key in list(self.pending):
            if key[0] == user_id:
                self.pending.pop(key).timer.cancel()

    def stop(self) -> None:
        for batch in self.pending.values():
            batch.timer.cancel()
        self.pending.clear()

    async def _extract(self, user_id: UUID, thread_id: str) -> None:
        try:
            accounts = self.memories.accounts
            async with accounts.memory_lock(user_id):
                settings = await accounts.memory(user_id)
                if not settings.enabled:
                    return
                snapshot = await self.graph.aget_state(graph_config(thread_id))
                rows = dialogue(snapshot_messages(snapshot), settings.since)
                if rows:
                    await self.memories.configured().add(rows, user_id=str(user_id), infer=True)
        except Exception as exc:
            logger.warning(
                "Memory extraction failed thread_id=%s error_type=%s",
                thread_id,
                type(exc).__name__,
            )
