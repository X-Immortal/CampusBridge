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
from support import auth_headers


async def test_delivery_context_only_reports_hint_availability_and_proof_summary(settings):
    stub = BusinessStub()
    proof_text = "测试凭证中的交付细节"
    attachment = "https://example.test/private/file.png"
    stub.routes[("GET", "/tasks/70")] = {
        "id": 70,
        "requesterId": 202,
        "providerId": 101,
        "status": "IN_PROGRESS",
        "title": "取件",
        "routeHint": "本人可读取的测试取件口令",
        "submissions": [
            {
                "proof": {"id": 44, "taskId": 70, "description": proof_text},
                "attachments": [{"id": 7, "fileUrl": attachment}],
            }
        ],
    }
    model = ScriptedModel()
    stub.task["routeHint"] = "发布者的测试取件口令"
    model.enqueue(
        tool_call("get_task_detail", {"task_id": 69}, "task"),
        tool_call("get_fulfillment_detail", {"task_id": 70}, "fulfillment"),
    )
    app = app_with_model(settings, model, stub)
    secret = stub.routes[("GET", "/tasks/70")]["routeHint"]
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "查看这次履约的交付方式")
        results = [
            json.loads(event["content"]) for event in events if event["type"] == "TOOL_CALL_RESULT"
        ]
        assert all(result["routeHintAvailable"] is True for result in results)
        assert results[-1]["submissions"] == [{"id": 44, "taskId": 70, "attachmentCount": 1}]
        cold = await client.get(f"/api/agent/v1/threads/{thread}", headers=auth_headers())
        state = await app.state.services.graph.aget_state({"configurable": {"thread_id": thread}})
        for value in (events, cold.text, model.calls, state.values):
            assert all(
                private not in str(value)
                for private in (secret, stub.task["routeHint"], proof_text, attachment)
            )
        outsider = await client.get(f"/api/agent/v1/threads/{thread}", headers=auth_headers(102))
        assert outsider.status_code == 404
