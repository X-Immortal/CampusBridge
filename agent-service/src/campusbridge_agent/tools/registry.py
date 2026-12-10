from collections.abc import Awaitable, Callable
from dataclasses import dataclass

from langchain_core.tools import BaseTool

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.memory.draft_sync import DraftSyncService
from campusbridge_agent.tools.common import PreparedWrite
from campusbridge_agent.tools.community import community_tools
from campusbridge_agent.tools.fulfillment import fulfillment_tools
from campusbridge_agent.tools.matching import matching_tools
from campusbridge_agent.tools.overview import Briefing, overview_tools
from campusbridge_agent.tools.tasks import task_tools

Preflight = Callable[[AgentRuntimeContext, dict, dict], Awaitable[PreparedWrite]]


@dataclass(frozen=True)
class ToolRegistry:
    tools: tuple[BaseTool, ...]
    preflight: dict[str, Preflight]
    briefing: Briefing

    @classmethod
    def build(cls, business: BusinessApi, drafts: DraftSyncService) -> "ToolRegistry":
        briefing = Briefing(business)
        tools = overview_tools(business, briefing)
        preflight = {}
        for group, restrictions in (
            task_tools(business, drafts),
            matching_tools(business, drafts),
            fulfillment_tools(business),
            community_tools(business),
        ):
            tools.extend(group)
            preflight.update(restrictions)
        return cls(tuple(tools), preflight, briefing)
