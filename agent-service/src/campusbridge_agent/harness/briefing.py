from langchain.agents.middleware import AgentMiddleware, hook_config

from campusbridge_agent.clients.business_api import BusinessApiError


class OpeningBriefing(AgentMiddleware):
    def __init__(self, briefing, surface):
        self.briefing = briefing
        self.surface = surface

    @hook_config(can_jump_to=["end"])
    async def abefore_agent(self, state, runtime):
        if state.get("briefing_done"):
            return None
        try:
            data = await self.briefing.read(runtime.context)
        except BusinessApiError as exc:
            if exc.http_status == 401:
                raise
            return None
        updates = {"briefing_done": True}
        if operations := self.surface(data):
            updates["ui_surfaces"] = {"opening_briefing": operations}
        if not state.get("messages"):
            updates["jump_to"] = "end"
        return updates
