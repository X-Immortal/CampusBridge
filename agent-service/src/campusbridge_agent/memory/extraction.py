"""Best-effort extraction from the latest conversation turns in LangGraph."""

import asyncio
import json
import logging
from collections.abc import Sequence
from datetime import datetime
from typing import Any, NamedTuple

from langchain_core.messages import AIMessage, BaseMessage, HumanMessage, ToolMessage
from langgraph.graph.state import CompiledStateGraph

from campusbridge_agent.config import Settings
from campusbridge_agent.harness.state import graph_config
from campusbridge_agent.memory.long_term import MemoryService
from campusbridge_agent.runtime import AgentRuntimeContext

logger = logging.getLogger(__name__)

RECENT_TURNS = 6


def dialogue(messages: Sequence[BaseMessage], since: datetime | None) -> list[dict[str, str]]:
    """Keep replies with their questions and stop at the sixth most recent request."""
    rows: list[dict[str, str]] = []
    turns = 0
    for message in reversed(messages):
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
        if not text.strip():
            continue
        rows.append({"role": role, "content": f"[{timestamp}] {text}" if timestamp else text})
        if isinstance(message, HumanMessage) and not (meta.get("questionId") or meta.get("steer")):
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
        memories: MemoryService,
        graph: CompiledStateGraph[Any, AgentRuntimeContext, Any, Any],
        tasks: asyncio.TaskGroup,
    ) -> None:
        self.memories = memories
        self.graph = graph
        self.tasks = tasks
        self.turns = settings.memory_extraction_turns
        self.idle = settings.memory_idle_seconds
        self.pending: dict[tuple[int, str], PendingBatch] = {}

    def record(self, user_id: int, thread_id: str, *, new_turn: bool) -> None:
        key = user_id, thread_id
        previous = self.pending.pop(key, None)
        if previous:
            previous.timer.cancel()
        turns = (previous.turns if previous else 0) + int(new_turn)
        if turns >= self.turns:
            self.tasks.create_task(self._extract(user_id, thread_id))
        else:
            timer = asyncio.get_running_loop().call_later(self.idle, self._idle, key)
            self.pending[key] = PendingBatch(turns, timer)

    def _idle(self, key: tuple[int, str]) -> None:
        self.pending.pop(key)
        self.tasks.create_task(self._extract(*key))

    def discard(self, user_id: int) -> None:
        for key in list(self.pending):
            if key[0] == user_id:
                self.pending.pop(key).timer.cancel()

    def stop(self) -> None:
        for batch in self.pending.values():
            batch.timer.cancel()
        self.pending.clear()

    async def _extract(self, user_id: int, thread_id: str) -> None:
        try:
            snapshot = await self.graph.aget_state(graph_config(thread_id))
            accounts = self.memories.accounts
            async with accounts.memory_lock(user_id):
                settings = await accounts.memory(user_id)
                if not settings.enabled:
                    return
                rows = dialogue(snapshot.values.get("messages", []), settings.since)
                if rows:
                    await self.memories.configured().add(rows, user_id=str(user_id), infer=True)
        except Exception as exc:
            logger.warning(
                "Memory extraction failed thread_id=%s error_type=%s",
                thread_id,
                type(exc).__name__,
            )
