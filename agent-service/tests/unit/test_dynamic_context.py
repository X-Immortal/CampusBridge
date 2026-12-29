from types import SimpleNamespace

from langchain_anthropic import ChatAnthropic
from langchain_core.messages import AIMessage, HumanMessage, SystemMessage, ToolMessage

from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.clients.generated.models.user_view_role import UserViewRole
from campusbridge_agent.harness.agent import DynamicContextInjectionMiddleware
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.tools.registry import ToolRegistry


async def test_dynamic_context_preserves_native_anthropic_request_format():
    model = ChatAnthropic(model="claude-sonnet-4-5", api_key="example-unused-key")
    runtime = SimpleNamespace(
        context=AgentRuntimeContext(
            1,
            "test-session",
            UserViewRole.USER,
            True,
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
        state={
            "active_draft_id": 3,
            "active_task_context": {"task_id": 42, "native_proof_id": 22, "proof_id": 22},
        },
        messages=messages,
        tools=[],
        override=lambda **changes: changes,
    )

    async def render(prepared):
        return SimpleNamespace(
            result=[],
            payload=model._get_request_payload(
                [SystemMessage("静态提示词"), *prepared["messages"]]
            ),
        )

    payload = (
        await DynamicContextInjectionMiddleware(frozenset()).awrap_model_call(request, render)
    ).payload
    assert payload["system"] == "静态提示词"
    assert "activeDraftId" in str(payload["messages"][-1]["content"])
    assert "sensitive-test-token" not in str(payload)
    assert '"taskId": 42' in str(payload["messages"][-1]["content"])
    assert "native_proof_id" not in str(payload)


async def test_unverified_users_can_access_community_but_not_drafts_or_recruitment():
    business = BusinessApi("http://business")
    try:
        registry = ToolRegistry.build(business)
        request = SimpleNamespace(
            runtime=SimpleNamespace(
                context=AgentRuntimeContext(
                    1, "session", UserViewRole.USER, False, "token", "trace"
                )
            ),
            state={},
            tools=list(registry.tools.values()),
            messages=[HumanMessage("我能做什么")],
            override=lambda **changes: changes,
        )

        async def names(prepared):
            return SimpleNamespace(result=[], names={tool.name for tool in prepared["tools"]})

        visible = (
            await DynamicContextInjectionMiddleware(registry.verified_only).awrap_model_call(
                request, names
            )
        ).names
        assert {"get_my_account_overview", "publish_community_post", "search_open_tasks"} <= visible
        assert not visible.intersection(
            {
                "save_task_draft",
                "publish_task",
                "edit_task",
                "accept_task_directly",
                "submit_task_application",
            }
        )
    finally:
        await business.close()
