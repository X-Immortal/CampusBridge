from scripted import (
    BusinessStub,
    ScriptedModel,
    app_with_model,
    create_thread,
    http_client,
    run,
    tool_call,
)
from support import auth_headers


async def test_authorized_delivery_hint_is_streamed_without_persisting_or_prompting_it(settings):
    stub = BusinessStub()
    stub.routes[("GET", "/fulfillments/40")] = {
        "fulfillment": {
            "id": 40,
            "taskId": 69,
            "requesterId": 202,
            "providerId": 101,
            "status": "IN_PROGRESS",
        },
        "task": {"id": 69, "title": "取件"},
        "routeHint": "本人可读取的测试取件口令",
    }
    model = ScriptedModel()
    model.enqueue(tool_call("get_fulfillment_detail", {"fulfillment_id": 40}))
    app = app_with_model(settings, model, stub)
    secret = stub.routes[("GET", "/fulfillments/40")]["routeHint"]
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "查看这次履约的交付方式")
        hints = [event for event in events if secret in str(event)]
        assert len(hints) == 1 and hints[0]["type"] == "ACTIVITY_SNAPSHOT", events
        assert all(secret not in str(messages) for messages in model.calls)
        state = await app.state.graph.aget_state({"configurable": {"thread_id": thread}})
        assert secret not in str(state.values)
        outsider = await client.get(f"/api/agent/v1/threads/{thread}", headers=auth_headers(102))
        assert outsider.status_code == 404
