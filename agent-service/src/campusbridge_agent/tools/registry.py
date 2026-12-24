from dataclasses import dataclass

from langchain_core.tools import BaseTool

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.tools.common import Preflight, RestoreApproval, require_verified
from campusbridge_agent.tools.community import community_tools
from campusbridge_agent.tools.drafts import draft_tools
from campusbridge_agent.tools.fulfillment import fulfillment_tools
from campusbridge_agent.tools.matching import matching_tools
from campusbridge_agent.tools.overview import overview_tools
from campusbridge_agent.tools.tasks import task_tools


@dataclass(frozen=True)
class ToolRegistry:
    tools: dict[str, BaseTool]
    preflight: dict[str, Preflight]
    verified_only: frozenset[str]
    restore: dict[str, RestoreApproval]

    @classmethod
    def build(cls, business: BusinessApi) -> "ToolRegistry":
        entries = [
            *overview_tools(business),
            *draft_tools(business),
            *task_tools(business),
            *matching_tools(business),
            *fulfillment_tools(business),
            *community_tools(business),
        ]
        return cls(
            tools={entry.tool.name: entry.tool for entry in entries},
            preflight={entry.tool.name: entry.prepare for entry in entries if entry.prepare},
            restore={entry.tool.name: entry.restore for entry in entries if entry.restore},
            verified_only=frozenset(entry.tool.name for entry in entries if entry.verified_only),
        )

    def check_access(self, name: str, context: AgentRuntimeContext) -> None:
        if name in self.verified_only:
            require_verified(context)
