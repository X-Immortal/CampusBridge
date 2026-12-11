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
    stub.routes[("GET", "/notifications/unread-count")] = {"unreadCount": 1}
    stub.routes[("GET", "/notifications")] = {
        "items": [
            {
                "id": 501,
                "title": "收到新的任务申请",
                "content": "小桥申请承接任务 #69，请尽快查看并选人",
                "type": "APPLICATION_CREATED",
                "relatedType": "TASK",
                "relatedId": 69,
                "createdAt": "2026-12-12T02:00:00+08:00",
            }
        ],
        "page": 1,
        "size": 10,
        "total": 1,
    }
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
        last_call = str(model.calls[-1])
        assert "小桥申请承接任务 #69" in last_call
        assert '"relatedType":"TASK"' in last_call
        assert '"relatedId":69' in last_call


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
