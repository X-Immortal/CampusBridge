from scripted import (
    BusinessStub,
    ScriptedModel,
    app_with_model,
    create_thread,
    http_client,
    run,
    tool_call,
)


async def test_notifications_are_only_read_on_request(settings):
    stub = BusinessStub()
    model = ScriptedModel()
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        empty, _ = await run(client, thread)
        assert empty.status_code == 400
        assert not model.calls
        await run(client, thread, "你好")
        assert not stub.calls
        model.enqueue(tool_call("list_unread_notifications", {}))
        _, events = await run(client, thread, "有未读通知吗")
        assert events[-1]["outcome"]["type"] == "success"
        assert sorted(c[1] for c in stub.calls) == ["/notifications", "/notifications/unread-count"]


async def test_fulfillments_use_one_page_of_business_summaries(settings):
    stub = BusinessStub()
    stub.routes[("GET", "/users/me/fulfillments")] = {
        "items": [
            {
                "fulfillment": {"id": i, "status": "IN_PROGRESS"},
                "task": {"id": i + 10, "title": f"任务{i}"},
            }
            for i in range(3)
        ],
        "page": 1,
        "size": 10,
        "total": 3,
    }
    model = ScriptedModel()
    model.enqueue(tool_call("list_my_fulfillments", {}))
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "查看我的履约")
        assert events[-1]["outcome"]["type"] == "success"
        assert "任务2" in str(model.calls[-1])
        assert [c[1] for c in stub.calls] == ["/users/me/fulfillments"]
