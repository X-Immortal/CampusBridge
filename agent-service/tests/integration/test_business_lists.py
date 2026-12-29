import json

from scripted import (
    BusinessStub,
    ScriptedModel,
    app_with_model,
    create_thread,
    http_client,
    run,
    tool_call,
)

from campusbridge_agent.ui.operations import surface_operations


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
    rows = [
        {
            "id": 10,
            "title": "代取快递",
            "status": "IN_PROGRESS",
            "providerId": 11,
            "requesterId": 12,
            "acceptedAt": "2026-12-12T09:00:00+08:00",
            "deliveryDeadline": "2026-12-12T11:00:00+08:00",
        },
        {"id": 11, "title": "代还图书", "status": "IN_PROGRESS"},
    ]
    stub.routes[("GET", "/users/me/tasks")] = {
        "items": [{**row, "routeHint": "内部路线", "deliveryLocation": "东门"} for row in rows],
        "page": 1,
        "size": 10,
        "total": len(rows),
    }
    model = ScriptedModel()
    model.enqueue(tool_call("list_my_fulfillments", {}))
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "查看我的履约")
        assert events[-1]["outcome"]["type"] == "success"
        page = next(json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT")
        assert page["items"] == rows
        assert [c[1] for c in stub.calls] == ["/users/me/tasks"]
        ops = surface_operations(
            "tasks", [{"id": "root", "component": "TaskList", "items": {"path": "/items"}}], page
        )
        assert ops[-1]["updateDataModel"]["value"] == page


async def test_pending_tasks_are_independent_of_unread_notifications(settings):
    stub = BusinessStub()
    stub.routes[("GET", "/users/me/tasks/pending-count")] = 1
    stub.routes[("GET", "/users/me/tasks/pending")] = {
        "items": [
            {
                "taskId": 69,
                "nextAction": "RESPOND",
                "negotiationId": 9,
                "deliveryDeadline": "2026-12-25T20:00:00",
            }
        ],
        "total": 1,
        "page": 1,
        "size": 5,
    }
    model = ScriptedModel()
    model.enqueue(
        tool_call("list_pending_tasks", {"count_only": True}, "count"),
        tool_call("list_pending_tasks", {}, "page"),
    )
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "查看待办")
        count, page = [json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"]
        assert count["total"] == page["total"] == 1
        assert page["items"][0]["nextAction"] == "RESPOND"
        assert page["items"][0]["deliveryDeadline"] == "2026-12-25T20:00:00+08:00"
        assert [c[1] for c in stub.calls] == [
            "/users/me/tasks/pending-count",
            "/users/me/tasks/pending",
        ]


async def test_dense_task_pages_retain_every_result(settings):
    stub = BusinessStub()
    model = ScriptedModel()
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        seen = []
        for page in (1, 2):
            stub.routes[("GET", "/tasks")] = {
                "items": [
                    {
                        "id": (page - 1) * 10 + i,
                        "title": "校内代取" * 20,
                        "location": "图书馆" * 30,
                        "rewardDescription": "详情" * 80,
                    }
                    for i in range(1, 11)
                ],
                "page": page,
                "size": 10,
                "total": 20,
            }
            model.enqueue(tool_call("search_open_tasks", {"page": page, "size": 10}, f"p{page}"))
            _, events = await run(client, thread, "看任务")
            result = next(
                json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"
            )
            assert result["hasMore"] == (page == 1)
            seen.extend(item["id"] for item in result["items"])
        assert seen == list(range(1, 21))


async def test_task_detail_reads_both_reputations_without_profile_requests(agent):
    client, model, stub = agent
    stub.task.update(
        status="IN_PROGRESS",
        requesterName="同学甲",
        providerId=202,
        providerName="同学乙",
        requesterReputation={
            "userId": 101,
            "verified": True,
            "completedCount": 5,
            "internalNote": "private",
        },
        providerReputation={"userId": 202, "positiveRate": 0.8, "reviewCount": 10},
    )
    thread = await create_thread(client)
    model.enqueue(tool_call("get_task_detail", {"task_id": 69}))
    _, events = await run(client, thread, "看任务和双方的合作记录")
    assert [c[1] for c in stub.calls] == ["/tasks/69"]
    result = next(json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT")
    assert result["requesterReputation"] == {"userId": 101, "verified": True, "completedCount": 5}
    assert result["providerReputation"] == stub.task["providerReputation"]


async def test_profile_reuses_homepage_summary_and_fetches_only_recent_reviews(agent):
    client, model, stub = agent
    summary = {"providerCompletedCount": 10, "requesterReviewCount": 7}
    stub.routes["GET", "/users/202/profile"] = {
        "userId": 202,
        "nickname": "同学乙",
        "reviewSummary": {**summary, "internalNote": "private"},
    }
    stub.routes["GET", "/users/202/reviews"] = {
        "items": [{"id": 8, "rating": 5, "comment": "准时"}],
        "page": 1,
        "total": 1,
        "size": 5,
    }
    thread = await create_thread(client)
    model.enqueue(tool_call("get_user_public_profile", {"user_id": 202}))
    _, events = await run(client, thread, "看看这位同学的评价")
    assert sorted(c[1] for c in stub.calls) == ["/users/202/profile", "/users/202/reviews"]
    result = next(json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT")
    assert result["reviewSummary"] == summary
    assert result["recentReviews"][0]["comment"] == "准时"


async def test_own_overview_reuses_profile_reputation_without_extra_queries(agent):
    client, model, stub = agent
    stub.routes["GET", "/users/101/profile"] = {
        "userId": 101,
        "nickname": "同学甲",
        "campus": "仙林",
        "verified": True,
        "reviewSummary": {
            "requesterCompletedCount": 3,
            "providerReviewCount": 4,
            "internalNote": "private",
        },
    }
    stub.routes["GET", "/verifications"] = {"status": "VERIFIED", "studentNumber": "private"}
    thread = await create_thread(client)
    model.enqueue(tool_call("get_my_account_overview", {}))
    _, events = await run(client, thread, "我的信用和积分")
    assert sorted(call[1] for call in stub.calls) == [
        "/points",
        "/users/101/profile",
        "/verifications",
    ]
    result = next(json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT")
    assert result["reviewSummary"] == {"requesterCompletedCount": 3, "providerReviewCount": 4}
    assert result["verification"] == {"status": "VERIFIED"}
    assert result["nickname"] == "同学甲"
    assert "private" not in str(result)
