from collections.abc import Callable
from typing import Any

from langchain.agents.middleware import AgentMiddleware, hook_config
from langgraph.runtime import Runtime

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApiError
from campusbridge_agent.harness.state import CampusBridgeAgentState
from campusbridge_agent.tools.overview import Briefing


class OpeningBriefing(AgentMiddleware[CampusBridgeAgentState, AgentRuntimeContext, Any]):
    def __init__(
        self, briefing: Briefing, surface: Callable[[dict[str, Any]], list[dict[str, Any]]]
    ) -> None:
        self.briefing = briefing
        self.surface = surface

    @hook_config(can_jump_to=["end"])
    async def abefore_agent(
        self, state: CampusBridgeAgentState, runtime: Runtime[AgentRuntimeContext]
    ) -> dict[str, Any] | None:
        if state.get("briefing_done"):
            return None
        try:
            assert runtime.context is not None
            data = await self.briefing.read(runtime.context)
        except BusinessApiError as exc:
            if exc.http_status == 401:
                raise
            return None
        updates: dict[str, Any] = {"briefing_done": True}
        if operations := self.surface(data):
            updates["ui_surfaces"] = {"opening_briefing": operations}
        if not state.get("messages"):
            updates["jump_to"] = "end"
        return updates
