from types import SimpleNamespace

from langchain_anthropic import ChatAnthropic
from langchain_core.messages import AIMessage, HumanMessage, SystemMessage, ToolMessage
from langchain_core.tools import Tool

from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole
from campusbridge_agent.harness.agent import DynamicContextInjectionMiddleware
from campusbridge_agent.runtime import AgentRuntimeContext


async def test_dynamic_context_preserves_native_anthropic_request_format():
    model = ChatAnthropic(model="claude-sonnet-4-5", api_key="example-unused-key")
    runtime = SimpleNamespace(
        context=AgentRuntimeContext(
            1,
            "test-session",
            UserViewRole.USER,
            False,
            "sensitive-test-token",
            "trace",
        )
    )
    messages = [
        HumanMessage("查看草稿"),
        AIMessage(
            content="",
            tool_calls=[
                {
                    "name": "list_my_task_drafts",
                    "args": {},
                    "id": "tool-1",
                }
            ],
        ),
        ToolMessage("草稿列表为空", tool_call_id="tool-1"),
        HumanMessage("继续"),
    ]
    request = SimpleNamespace(
        runtime=runtime,
        state={},
        messages=messages,
        tools=[Tool(name="list_my_task_drafts", func=list, description="查询我的草稿")],
        override=lambda **changes: {**vars(request), **changes},
    )

    async def render(prepared):
        assert prepared["tools"] == request.tools
        assert '"verified": false' in prepared["messages"][-2].text
        return SimpleNamespace(
            result=[],
            payload=model._get_request_payload(
                [SystemMessage("静态提示词"), *prepared["messages"]]
            ),
        )

    payload = (await DynamicContextInjectionMiddleware().awrap_model_call(request, render)).payload
    assert payload["system"] == "静态提示词"
    assert "Asia/Shanghai" in str(payload["messages"][-1]["content"])
    assert "sensitive-test-token" not in str(payload)
    assert "继续" in str(payload["messages"][-1]["content"])
