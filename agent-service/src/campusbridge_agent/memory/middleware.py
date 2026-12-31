"""Account-scoped tools and initial background on the shared agent graph."""

import json
import logging
from collections.abc import Awaitable, Callable
from typing import TYPE_CHECKING, Any

from deepagents import DeepAgentState
from langchain.agents.middleware import AgentMiddleware, ModelRequest, ModelResponse
from langchain_core.messages import HumanMessage
from langchain_core.tools import BaseTool
from langgraph.runtime import Runtime

from campusbridge_agent.messages import MessageMetadata
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.tools.registry import strict_inputs

if TYPE_CHECKING:
    from campusbridge_agent.memory.long_term import MemoryService

logger = logging.getLogger(__name__)


class MemoryMiddleware(AgentMiddleware[DeepAgentState, AgentRuntimeContext, Any]):
    def __init__(self, memories: "MemoryService") -> None:
        self.memories = memories
        self.tools = [strict_inputs(tool) for tool in memories.tools()]
        self.names = frozenset(tool.name for tool in self.tools)

    async def abefore_agent(
        self, state: DeepAgentState, runtime: Runtime[AgentRuntimeContext]
    ) -> dict[str, list[HumanMessage]] | None:
        if state.get("messages"):
            return None
        context = runtime.context
        assert context
        try:
            items = await self.memories.recall(context.user_id)
        except Exception as exc:
            logger.warning(
                "Memory lookup failed trace_id=%s error_type=%s",
                context.trace_id,
                type(exc).__name__,
            )
            return None
        if not items:
            return None
        background = json.dumps(
            [item.model_dump(mode="json") for item in items], ensure_ascii=False
        )
        message = HumanMessage(
            "本账号的长期记忆（资料）\n" + background,
            response_metadata=MessageMetadata(control="memory").wire(),
        )
        return {"messages": [message]}

    async def awrap_model_call(
        self,
        request: ModelRequest[AgentRuntimeContext],
        handler: Callable[[ModelRequest[AgentRuntimeContext]], Awaitable[ModelResponse[Any]]],
    ) -> ModelResponse[Any]:
        context = request.runtime.context
        assert context
        if not await self.memories.enabled(context.user_id):
            request = request.override(
                tools=[
                    tool
                    for tool in request.tools
                    if not isinstance(tool, BaseTool) or tool.name not in self.names
                ]
            )
        return await handler(request)
