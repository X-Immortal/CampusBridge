from core_data import proof, reputation
from scripted import (
    create_thread,
    run,
    tool_call,
    tool_results,
)
from support import auth_headers, business_id


async def test_delivery_context_includes_authorized_text_and_keeps_attachments_in_core(agent):
    client, model, stub = agent
    proof_text = "测试凭证中的交付细节"
    attachment = "https://example.test/private/file.png"
    secret = "本人可读取的测试取件口令"
    submission = proof(business_id(44), business_id(70), proof_text, submitterId=business_id(101))
    stub.routes[("GET", f"/tasks/{business_id(70)}")] = {
        **stub.task,
        "myRole": "PROVIDER",
        "requesterReputation": reputation(business_id(202)),
        "providerReputation": reputation(business_id(101)),
        "id": business_id(70),
        "requesterId": business_id(202),
        "providerId": business_id(101),
        "status": "IN_PROGRESS",
        "title": "取件",
        "routeHint": secret,
        "submissions": [
            {
                "proof": submission,
                "attachments": [
                    {
                        "id": business_id(7),
                        "fileUrl": attachment,
                        "contentType": "image/png",
                        "fileName": "proof.png",
                        "size": 128,
                    }
                ],
            }
        ],
    }
    stub.task["routeHint"] = "发布者的测试取件口令"
    model.enqueue(
        tool_call("get_task_detail", {"taskId": business_id(69)}, "task"),
        tool_call("get_task_detail", {"taskId": business_id(70)}, "fulfillment"),
    )
    thread = await create_thread(client)
    _, events = await run(client, thread, "查看这次履约的交付方式")
    results = tool_results(events)
    assert [row["routeHint"] for row in results] == [stub.task["routeHint"], secret]
    assert results[-1]["submissions"] == [
        {
            "proof": {**submission, "uri": f"cb://proof/{business_id(70)}/{business_id(44)}"},
            "attachments": [
                {
                    "id": business_id(7),
                    "uri": f"cb://proof/{business_id(70)}/{business_id(44)}/image/{business_id(7)}",
                }
            ],
        }
    ]
    cold = await client.get(f"/api/agent/v1/threads/{thread}", headers=auth_headers())
    for value in (events, cold.text, model.calls[-1]):
        assert secret in str(value) and proof_text in str(value)
        assert attachment not in str(value)
    outsider = await client.get(
        f"/api/agent/v1/threads/{thread}", headers=auth_headers(business_id(102))
    )
    assert outsider.status_code == 404
