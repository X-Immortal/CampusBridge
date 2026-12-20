from dataclasses import dataclass

from langchain_core.tools import BaseTool

from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.memory.threads import Threads
from campusbridge_agent.tools.common import Preflight
from campusbridge_agent.tools.community import community_tools
from campusbridge_agent.tools.fulfillment import fulfillment_tools
from campusbridge_agent.tools.matching import matching_tools
from campusbridge_agent.tools.overview import overview_tools
from campusbridge_agent.tools.tasks import task_tools


@dataclass(frozen=True)
class ToolRegistry:
    tools: tuple[BaseTool, ...]
    preflight: dict[str, Preflight]

    @classmethod
    def build(cls, business: BusinessApi, threads: Threads) -> "ToolRegistry":
        tools = overview_tools(business)
        preflight = {}
        for group, restrictions in (
            task_tools(business, threads),
            matching_tools(business),
            fulfillment_tools(business),
            community_tools(business),
        ):
            tools.extend(group)
            preflight.update(restrictions)
        return cls(tuple(tools), preflight)
