import json

from core_data import CREATED_AT, application, applied_task, reputation, task_item
from scripted import (
    BusinessStub,
    ScriptedModel,
    app_with_model,
    create_thread,
    finished,
    http_client,
    run,
    tool_call,
)


async def test_notifications_are_only_read_on_request(settings):
    stub = BusinessStub()
    stub.routes[("GET", "/notifications/unread-count")] = {
        "unreadCount": 11,
        "task": 11,
        "social": 0,
        "system": 0,
    }
    stub.routes[("GET", "/notifications")] = {
        "items": [
            {
                "id": 501,
                "title": "收到新的任务申请",
                "content": "小桥申请承接任务 #69，请尽快查看并选人",
                "type": "APPLICATION_CREATED",
                "relatedType": "TASK",
                "relatedId": 69,
                "actor": None,
                "applicationId": 8,
                "negotiationId": None,
                "proofId": None,
                "readAt": None,
                "reply": None,
                "subjectTitle": "代取快递",
                "targetUnavailable": False,
                "createdAt": "2026-12-12T02:00:00+08:00",
            }
        ],
        "page": 2,
        "size": 10,
        "total": 11,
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
        model.enqueue(tool_call("get_unread_count", {}, "count"))
        _, count = await run(client, thread, "还有几条未读通知？")
        assert "unreadCount" in str(count)
        assert [c[1] for c in stub.calls] == ["/notifications/unread-count"]
        model.enqueue(
            tool_call(
                "list_notifications",
                {
                    "unreadOnly": True,
                    "page": 2,
                    "size": 10,
                    "category": "TASK",
                    "types": ["APPLICATION_CREATED"],
                },
            )
        )
        _, events = await run(client, thread, "看下第二页申请通知")
        assert finished(events)
        assert [c[1] for c in stub.calls] == ["/notifications/unread-count", "/notifications"]
        assert dict(stub.queries[-1]) == {
            "unreadOnly": "true",
            "page": "2",
            "size": "10",
            "category": "TASK",
            "types": "APPLICATION_CREATED",
        }
        last_call = str(model.calls[-1])
        assert "小桥申请承接任务 #69" in last_call
        assert '"relatedType":"TASK"' in last_call
        assert '"relatedId":69' in last_call


async def test_my_applications_passes_filters_to_the_paged_endpoint(agent):
    client, model, stub = agent
    path = "/task-applications/mine/page"
    page = {
        "items": [
            {
                "application": application(81, 202, "五点到"),
                "task": applied_task(title="取快递", matchingMode="APPLICATION"),
            }
        ],
        "page": 2,
        "size": 1,
        "total": 2,
    }
    stub.routes["GET", path] = page
    args = {"status": "PENDING", "keyword": "快递", "sortBy": "OLDEST", "page": 2, "size": 1}
    model.enqueue(tool_call("list_my_applications", args))
    _, events = await run(client, await create_thread(client), "按申请时间正序看第二条快递申请")
    (result,) = [json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"]
    item = result["items"][0]
    assert item["application"].pop("uri") == "cb://application/69/81"
    assert item["task"].pop("uri") == "cb://task/69"
    assert item["task"]["requesterReputation"].pop("uri") == "cb://user/101"
    assert result == page
    assert [call[:2] for call in stub.calls] == [("GET", path)]
    assert dict(stub.queries[0]) == {key: str(value) for key, value in args.items()}


async def test_fulfillments_use_one_page_of_business_summaries(settings):
    stub = BusinessStub()
    rows = [
        task_item(
            id=task_id,
            title=title,
            status="IN_PROGRESS",
            providerId=11,
            providerReputation=reputation(11),
            acceptedAt=CREATED_AT,
        )
        for task_id, title in [(10, "代取快递"), (11, "代还图书")]
    ]
    stub.routes[("GET", "/users/me/tasks")] = {
        "items": rows,
        "page": 1,
        "size": 10,
        "total": len(rows),
    }
    model = ScriptedModel()
    model.enqueue(
        tool_call("list_my_tasks", {"status": "IN_PROGRESS", "role": "REQUESTER", "size": 10})
    )
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "查看我的履约")
        assert finished(events)
        page = next(json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT")
        for item in page["items"]:
            assert item.pop("uri") == f"cb://task/{item['id']}"
            assert item["requesterReputation"].pop("uri") == "cb://user/101"
            assert item["providerReputation"].pop("uri") == "cb://user/11"
        assert page["items"] == rows
        assert [c[1] for c in stub.calls] == ["/users/me/tasks"]
        assert dict(stub.queries[-1]) == {
            "status": "IN_PROGRESS",
            "role": "REQUESTER",
            "size": "10",
        }


async def test_pending_tasks_are_independent_of_unread_notifications(settings):
    stub = BusinessStub()
    stub.routes[("GET", "/users/me/tasks/pending-count")] = 1
    stub.routes[("GET", "/users/me/tasks/pending")] = {
        "items": [
            {
                "taskId": 69,
                "title": "代取快递",
                "taskStatus": "IN_PROGRESS",
                "nextAction": "RESPOND",
                "candidateCount": 0,
                "myRole": "REQUESTER",
                "deadline": "2026-12-25T18:00:00",
                "dueAt": "2026-12-25T19:00:00",
                "rewardType": "FREE",
                "rewardAmount": None,
                "rewardDescription": None,
                "peerId": 202,
                "peerName": "小桥",
                "proofId": None,
                "cancellationAt": None,
                "submittedAt": None,
                "updatedAt": CREATED_AT,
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
        tool_call("get_pending_task_count", {}, "count"),
        tool_call("list_pending_tasks", {}, "page"),
    )
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "查看待办")
        count, page = [json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"]
        assert count == page["total"] == 1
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
                        **task_item(),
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
            assert result["page"] == page and result["size"] == 10 and result["total"] == 20
            seen.extend(item["id"] for item in result["items"])
        assert seen == list(range(1, 21))


async def test_task_detail_reads_both_reputations_without_profile_requests(agent):
    client, model, stub = agent
    stub.task.update(
        status="IN_PROGRESS",
        requesterName="同学甲",
        providerId=202,
        providerName="同学乙",
        requesterReputation=reputation(101, completedCount=5, internalNote="private"),
        providerReputation=reputation(202, positiveRate=80, reviewCount=10, completedCount=10),
    )
    thread = await create_thread(client)
    model.enqueue(tool_call("get_task_detail", {"taskId": 69}))
    _, events = await run(client, thread, "看任务和双方的合作记录")
    assert [c[1] for c in stub.calls] == ["/tasks/69"]
    result = next(json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT")
    assert result["requesterReputation"] == reputation(101, completedCount=5, uri="cb://user/101")
    assert result["providerReputation"].pop("uri") == "cb://user/202"
    assert result["providerReputation"] == stub.task["providerReputation"]


async def test_public_profile_and_reviews_are_independent_queries(agent):
    client, model, stub = agent
    profile = {
        "userId": 202,
        "nickname": "同学乙",
        "college": "软件学院",
        "bio": "校电视台",
        "skillTags": ["剪辑"],
        "interestTags": ["动画"],
        "avatarUrl": None,
        "campus": "仙林",
        "verified": True,
        "followedByCurrentUser": False,
        "followerCount": 8,
        "followingCount": 3,
        "mutualFollow": False,
        "reviewSummary": {
            "averageRating": 5,
            "providerBreachCount": 0,
            "providerCompletedCount": 10,
            "providerPositiveRate": 100,
            "providerReviewCount": 6,
            "requesterBreachCount": 0,
            "requesterCompletedCount": 0,
            "requesterPositiveRate": 0,
            "requesterReviewCount": 0,
        },
    }
    stub.routes["GET", "/users/202/profile"] = profile
    stub.routes["GET", "/users/202/reviews"] = {
        "items": [
            {
                "id": 8,
                "rating": 5,
                "comment": "准时",
                "revieweeRole": "PROVIDER",
                "reviewerId": 101,
                "reviewerNickname": "小陈",
                "reviewerVerified": True,
                "reviewerAvatarUrl": None,
                "taskId": 69,
                "taskTitle": "代取快递",
                "createdAt": CREATED_AT,
            }
        ],
        "page": 2,
        "size": 5,
        "total": 6,
    }
    thread = await create_thread(client)
    model.enqueue(tool_call("get_user_public_profile", {"userId": 202}))
    _, events = await run(client, thread, "她擅长什么？")
    assert [c[1] for c in stub.calls] == ["/users/202/profile"]
    assert next(json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT") == {
        **profile,
        "uri": "cb://user/202",
    }
    model.enqueue(tool_call("list_user_reviews", {"userId": 202, "page": 2, "size": 5}, "reviews"))
    _, events = await run(client, thread, "再看看第二页的合作评价")
    assert stub.calls[-1][1] == "/users/202/reviews"
    assert dict(stub.queries[-1]) == {"page": "2", "size": "5"}
    assert "准时" in str(events)


async def test_points_query_needs_only_the_points_api(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    model.enqueue(tool_call("get_my_points", {}))
    _, events = await run(client, thread, "我还有多少积分？")
    assert [c[1] for c in stub.calls] == ["/points"]
    result = next(json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT")
    assert result["balance"] == stub.balance


async def test_get_task_detail_preserves_dispute_reason_and_ruling_note(agent):
    client, model, stub = agent
    stub.task["dispute"] = {
        "id": 7,
        "status": "RESOLVED",
        "taskId": 69,
        "taskStatus": "CANCELLED",
        "handlerId": 301,
        "handledAt": "2026-12-12T10:00:00+08:00",
        "initiatorId": 101,
        "initiatorRole": "REQUESTER",
        "createdAt": CREATED_AT,
        "reason": "物品破损",
        "ruling": "PROVIDER_BREACH",
        "rulingNote": "外包装未封好",
    }
    thread = await create_thread(client)
    model.enqueue(tool_call("get_task_detail", {"taskId": 69}))
    _, events = await run(client, thread, "为什么这么裁定？")
    result = next(json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT")
    assert result["dispute"] == stub.task["dispute"]
