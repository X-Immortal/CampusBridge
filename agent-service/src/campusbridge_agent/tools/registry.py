from dataclasses import dataclass

from langchain_core.tools import BaseTool
from pydantic import BaseModel

from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.tools.common import Preflight, RestoreApproval, require_verified
from campusbridge_agent.tools.community import community_tools
from campusbridge_agent.tools.drafts import draft_tools
from campusbridge_agent.tools.fulfillment import fulfillment_tools
from campusbridge_agent.tools.matching import matching_tools
from campusbridge_agent.tools.negotiations import negotiation_tools
from campusbridge_agent.tools.overview import overview_tools
from campusbridge_agent.tools.tasks import task_tools


def strict_inputs(tool: BaseTool) -> BaseTool:
    # LangChain derives separate Pydantic models for execution and model-visible arguments.
    for schema in (tool.get_input_schema(), tool.tool_call_schema):
        if not isinstance(schema, type) or not issubclass(schema, BaseModel):
            raise TypeError(f"{tool.name} requires a Pydantic input schema")
        if schema.model_config.get("extra") != "forbid":
            schema.model_config["extra"] = "forbid"
            schema.model_rebuild(force=True)
    return tool


@dataclass(frozen=True)
class ToolRegistry:
    tools: dict[str, BaseTool]
    preflight: dict[str, Preflight]
    direct_writes: dict[str, str]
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
            *negotiation_tools(business),
            *community_tools(business),
        ]
        return cls(
            tools={entry.tool.name: strict_inputs(entry.tool) for entry in entries},
            preflight={entry.tool.name: entry.prepare for entry in entries if entry.prepare},
            direct_writes={
                entry.tool.name: entry.direct_write for entry in entries if entry.direct_write
            },
            restore={entry.tool.name: entry.restore for entry in entries if entry.restore},
            verified_only=frozenset(entry.tool.name for entry in entries if entry.verified_only),
        )

    def check_access(self, name: str, context: AgentRuntimeContext) -> None:
        if name in self.verified_only:
            require_verified(context)
