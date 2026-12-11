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


async def test_authorized_delivery_hint_is_only_reported_as_available(settings):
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
    stub.task["routeHint"] = "发布者的测试取件口令"
    stub.routes[("GET", "/users/101/profile")] = {"userId": 101, "nickname": "发单者"}
    stub.routes[("GET", "/users/101/review-summary")] = {}
    model.enqueue(
        tool_call("get_task_detail", {"task_id": 69}, "task"),
        tool_call("get_fulfillment_detail", {"fulfillment_id": 40}, "fulfillment"),
    )
    app = app_with_model(settings, model, stub)
    secret = stub.routes[("GET", "/fulfillments/40")]["routeHint"]
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "查看这次履约的交付方式")
        assert "routeHintAvailable" in str(events)
        cold = await client.get(f"/api/agent/v1/threads/{thread}", headers=auth_headers())
        state = await app.state.graph.aget_state({"configurable": {"thread_id": thread}})
        for hint in (secret, stub.task["routeHint"]):
            assert all(
                hint not in str(value) for value in (events, cold.text, model.calls, state.values)
            )
        outsider = await client.get(f"/api/agent/v1/threads/{thread}", headers=auth_headers(102))
        assert outsider.status_code == 404
