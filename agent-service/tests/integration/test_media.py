"""Images share the ordinary user and tool message paths."""

import asyncio
import json
from base64 import b64decode

import httpx2
from core_data import error_response
from langchain_core.messages import HumanMessage, ToolMessage
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    app_with_model,
    create_thread,
    http_client,
    paused_model,
    run,
    thread_detail,
    tool_call,
)
from support import PNG, auth_headers, business_id

from campusbridge_agent.clients.generated.models.error_response_code import ErrorResponseCode
from campusbridge_agent.main import create_app
from campusbridge_agent.models.registry import ModelRegistry

PHOTO = {"type": "image", "source": {"type": "data", "mimeType": "image/png", "value": PNG}}
BLOCK = {"type": "image", "mime_type": "image/png", "base64": PNG}


def text(value):
    return {"type": "text", "text": value}


async def test_user_photos_and_steer_preserve_blocks_and_references_after_restart(
    settings, monkeypatch
):
    model, entered, release = paused_model()
    app = app_with_model(settings, model, BusinessStub())
    parts = [text(f"[代取包裹](cb://task/{business_id(69)})的地点"), PHOTO, text("对比"), PHOTO]
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(20):
        thread = await create_thread(client)
        queue = app.state.services.threads
        read_after = queue.read_after
        loaded = []

        async def count_reads(thread_id, offset):
            rows = await read_after(thread_id, offset)
            loaded.extend(row.message.id for row in rows)
            return rows

        monkeypatch.setattr(queue, "read_after", count_reads)
        task = asyncio.create_task(run(client, thread, [PHOTO], runId="photos"))
        await entered.wait()
        try:
            resp = await client.post(
                f"{PREFIX}/threads/{thread}/steer",
                headers=auth_headers(),
                json={
                    "messages": [{"role": "user", "id": "two", "content": parts}],
                },
            )
            assert resp.status_code == 200, resp.text
        finally:
            release.set()
        _, events = await task
        assert events[-1]["type"] == "RUN_FINISHED"
        assert PNG not in str(events)
        turns = [
            m
            for m in model.calls[-1]
            if isinstance(m, HumanMessage) and isinstance(m.content, list)
        ]
        assert loaded == [turns[0].id, resp.json()["data"]["messageId"]]
        assert turns[1].id == loaded[1]
        assert turns[0].content[-1] == BLOCK
        assert turns[1].content[1:] == [
            text(f"[代取包裹](cb://task/{business_id(69)})的地点"),
            BLOCK,
            text("对比"),
            BLOCK,
        ]
        header = turns[1].content_blocks[0]
        assert header["type"] == "text"
    cold = app_with_model(settings, ScriptedModel(), BusinessStub())
    async with cold.router.lifespan_context(cold), http_client(cold) as client:
        detail = await thread_detail(client, thread)
        assert detail["title"] == "图片消息"
        users = [i for i in detail["timeline"] if i.get("role") == "user"]
        assert [i["content"] for i in users] == [[PHOTO], parts]


async def test_invalid_media_and_total_text_limit_rejected_before_inference(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    for invalid in [
        [text("a" * 4000), PHOTO, text("b" * 4001)],
        [text("  ")],
        [{"type": "image", "source": {"type": "url", "value": "https://example.invalid/photo"}}],
        [{"type": "image", "source": {**PHOTO["source"], "value": "::invalid"}}],
        [{"type": "image", "source": {**PHOTO["source"], "value": "dGVzdA=="}}],
        [{"type": "image", "source": {**PHOTO["source"], "mimeType": "image/jpeg"}}],
        [{"type": "audio", "source": PHOTO["source"]}],
    ]:
        response, _ = await run(client, thread, invalid)
        assert response.status_code == 400, response.text
    assert not model.calls
    _, events = await run(client, thread, [text("a" * 4000), PHOTO, text("b" * 4000)])
    assert events[-1]["type"] == "RUN_FINISHED"


async def test_business_response_with_a_non_image_content_type_is_an_error(agent):
    client, model, business = agent
    thread = await create_thread(client)
    business.routes[("GET", f"/users/{business_id(42)}/avatar")] = httpx2.Response(
        200, content=b"not an image", headers={"Content-Type": "text/html"}
    )
    model.enqueue(tool_call("read_user_avatar", {"userId": business_id(42)}, "image"))
    _, events = await run(client, thread, "头像里有什么？")
    result = next(e["content"] for e in events if e["type"] == "TOOL_CALL_RESULT")
    assert json.loads(result)["code"] == "BUSINESS_API_INVALID_RESPONSE"
    assert "not an image" not in str(events)
    assert next(m for m in model.calls[-1] if isinstance(m, ToolMessage)).status == "error"


async def test_business_image_tools_use_generated_paths_and_only_publish_receipts(settings):
    headers = auth_headers()
    cases = [
        (
            "read_completion_image",
            {"taskId": business_id(69), "proofId": business_id(52), "fileId": business_id(17)},
            f"tasks/{business_id(69)}/completion/{business_id(52)}/images/{business_id(17)}",
            f"cb://proof/{business_id(69)}/{business_id(52)}/image/{business_id(17)}",
        ),
        (
            "read_post_image",
            {"postId": business_id(2), "fileId": business_id(9)},
            f"posts/{business_id(2)}/images/{business_id(9)}",
            f"cb://post/{business_id(2)}/image/{business_id(9)}",
        ),
        (
            "read_user_avatar",
            {"userId": business_id(42)},
            f"users/{business_id(42)}/avatar",
            f"cb://user/{business_id(42)}/avatar",
        ),
        (
            "read_dispute_image",
            {"id": business_id(4), "fileId": business_id(91)},
            f"disputes/{business_id(4)}/images/{business_id(91)}",
            f"cb://dispute/{business_id(4)}/image/{business_id(91)}",
        ),
        (
            "read_message_image",
            {
                "conversationId": business_id(78),
                "messageId": business_id(7),
                "fileId": business_id(31),
            },
            f"conversations/{business_id(78)}/messages/{business_id(7)}/images/{business_id(31)}",
            f"cb://message/{business_id(78)}/{business_id(7)}/image/{business_id(31)}",
        ),
    ]
    calls = []

    def respond(request):
        assert request.headers["Authorization"] == headers["Authorization"]
        calls.append(request.url.path)
        if request.url.path.endswith(f"/{business_id(99)}/avatar"):
            return error_response(404, ErrorResponseCode.USER_NOT_FOUND, "头像文件不存在")
        return httpx2.Response(200, content=b64decode(PNG), headers={"Content-Type": "image/png"})

    model = ScriptedModel()
    model.enqueue(
        *(tool_call(tool, args, tool) for tool, args, _, _ in cases),
        tool_call("read_user_avatar", {"userId": business_id(99)}, "missing"),
    )
    app = create_app(
        settings,
        models=ModelRegistry(main_agent=model),
        business_transport=httpx2.MockTransport(respond),
    )
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client, headers)
        _, events = await run(client, thread, "核对这几张照片", headers=headers)
        assert events[-1]["type"] == "RUN_FINISHED"
        assert calls == ["/api/v1/" + p for _, _, p, _ in cases] + [
            f"/api/v1/users/{business_id(99)}/avatar"
        ]
        timeline = (await thread_detail(client, thread))["timeline"]
        assert PNG not in str(events) and PNG not in str(timeline)
        results = {e["toolCallId"]: e["content"] for e in events if e["type"] == "TOOL_CALL_RESULT"}
        assert results == {
            i["toolCallId"]: i["content"] for i in timeline if i["kind"] == "tool_result"
        }
        messages = {m.tool_call_id: m for m in model.calls[-1] if isinstance(m, ToolMessage)}
        assert messages["missing"].status == "error" and "头像文件不存在" in results["missing"]
        for name, args, _, uri in cases:
            assert messages[name].content == [text(results[name]), BLOCK]
            receipt = json.loads(results[name])
            assert receipt.pop("message").startswith("已查看")
            assert receipt == {**args, "uri": uri}
        stored = await app.state.services.graph.aget_state({"configurable": {"thread_id": thread}})
        assert sum(PNG in str(m.content) for m in stored.values["messages"]) == len(cases)
