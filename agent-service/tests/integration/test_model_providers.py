"""Run both provider SDKs offline and inspect their actual SSE requests."""

import json
from collections.abc import Callable
from functools import partial

import httpx
import httpx2
import pytest
from langchain_core.messages import AIMessage, HumanMessage, ImageContentBlock, ToolMessage
from scripted import (
    BusinessStub,
    app_with_model,
    create_thread,
    finished,
    http_client,
    run,
    thread_detail,
    tool_call,
)
from support import PNG, business_id

from campusbridge_agent.config import ChatModelSettings
from campusbridge_agent.models import registry

TOOL = "list_my_task_drafts"
ANSWER = "目前没有草稿。"
CALL_ID = "draft_list_1"


def mock_provider_client(
    provider: str, respond: Callable[[bytes], str], media_type: str
) -> httpx.AsyncClient | httpx2.AsyncClient:
    headers = {"content-type": media_type}
    if provider == "anthropic":
        return httpx2.AsyncClient(
            transport=httpx2.MockTransport(
                lambda request: httpx2.Response(
                    200, headers=headers, content=respond(request.content)
                )
            )
        )
    return httpx.AsyncClient(
        transport=httpx.MockTransport(
            lambda request: httpx.Response(200, headers=headers, content=respond(request.content))
        )
    )


def provider_model(provider, transport, monkeypatch, *, use_responses_api=None):
    monkeypatch.setattr(
        registry, "init_chat_model", partial(registry.init_chat_model, http_async_client=transport)
    )
    config = ChatModelSettings.model_validate(
        {
            "provider": provider,
            "name": "claude-sonnet-4-5" if provider == "anthropic" else "gpt-4.1-mini",
            "api_key": "test-only",
            "base_url": "https://example.invalid/v1",
            "use_responses_api": use_responses_api,
        }
    )
    model = registry.chat_model(config, timeout=10, temperature=0)
    assert model is not None
    return model


def responses_stream(number, parts):
    response = {
        "id": f"resp_{number}",
        "object": "response",
        "created_at": 1234567890,
        "model": "gpt-4.1-mini",
        "status": "in_progress",
        "output": [],
    }
    frames = []

    def emit(kind, **fields):
        event = {"type": "response." + kind, "sequence_number": len(frames), **fields}
        frames.append("data: " + json.dumps(event) + "\n\n")

    emit("created", response=response)
    for i, (phase, text) in enumerate(parts):
        item = {
            "type": "message",
            "id": f"msg_{number}_{i}",
            "role": "assistant",
            "status": "in_progress",
            "content": [],
        }
        if phase:
            item["phase"] = phase
        emit("output_item.added", output_index=i, item=item)
        position = {"output_index": i, "content_index": 0, "item_id": item["id"]}
        for delta in (text[:1], text[1:]):
            emit("output_text.delta", **position, delta=delta, logprobs=[])
        emit("output_text.done", **position, text=text, logprobs=[])
        item.update(
            status="completed", content=[{"type": "output_text", "text": text, "annotations": []}]
        )
        emit("output_item.done", output_index=i, item=item)
        response["output"].append(item)
    emit("completed", response={**response, "status": "completed"})
    return "".join(frames) + "data: [DONE]\n\n"


@pytest.mark.parametrize(
    ("same_response", "answer_phase"),
    [(True, "final_answer"), (False, "final_answer"), (True, None)],
)
async def test_responses_phases_stream_history_and_replay(
    settings, monkeypatch, same_response, answer_phase
):
    calls = []
    progress = [("commentary", "我先查看任务。"), ("commentary", "正在核对时间。")]
    final = [(answer_phase, "下午可以取件。")]

    def respond(content):
        calls.append(json.loads(content))
        if len(calls) == 1:
            return responses_stream(1, progress + final if same_response else progress)
        return responses_stream(len(calls), final)

    async with mock_provider_client("openai", respond, "text/event-stream") as transport:
        model = provider_model("openai", transport, monkeypatch, use_responses_api=True)
        app = app_with_model(settings, model, BusinessStub())
        async with app.router.lifespan_context(app), http_client(app) as client:
            thread = await create_thread(client)
            _, events = await run(client, thread, "什么时候取件？")
            assert finished(events), events
            assert len(calls) == (1 if same_response else 2)
            detail = await thread_detail(client, thread)
            rows = detail["timeline"][1:]
            assert [row["content"] for row in rows] == [text for _, text in progress + final]
            assert not detail["canContinue"]
            assert all("durationMs" not in row for row in rows[:-1])
            terminal = events[-1]["metadata"]
            assert rows[-1]["durationMs"] == terminal["durationMs"]
            assert rows[-1]["itemId"] == "message:" + terminal["finalAnswerId"]
            text_events = [e for e in events if e["type"].startswith("TEXT_MESSAGE_")]
            assert len({e["messageId"] for e in text_events}) == len(rows)
            for i, row in enumerate(rows):
                group = text_events[i * 4 : i * 4 + 4]
                assert [e["type"].removeprefix("TEXT_MESSAGE_") for e in group] == [
                    "START",
                    "CONTENT",
                    "CONTENT",
                    "END",
                ]
                assert all("message:" + e["messageId"] == row["itemId"] for e in group)
                assert "".join(e.get("delta", "") for e in group) == row["content"]
            await run(client, thread, "再确认一次")
            replay = [m for m in calls[-1]["input"] if m.get("role") == "assistant"]
            assert [(m.get("phase"), m["content"][0]["text"]) for m in replay] == progress + final


def chat_completions(tool):
    parts = (
        [
            {
                "tool_calls": [
                    {
                        "index": 0,
                        "id": CALL_ID,
                        "type": "function",
                        "function": {"arguments": '{"size":', "name": TOOL},
                    },
                    {
                        "index": 1,
                        "id": "task_lookup",
                        "type": "function",
                        "function": {"name": "get_task_detail", "arguments": '{"taskId":'},
                    },
                ]
            },
            {
                "tool_calls": [
                    {"index": 0, "function": {"arguments": "2}"}},
                    {"index": 1, "function": {"arguments": json.dumps(business_id(69)) + "}"}},
                ]
            },
        ]
        if tool
        else [{"content": ANSWER}]
    )
    for delta in [{"role": "assistant"}, *parts, {}]:
        chunk = {
            "id": "chatcmpl-tool" if tool else "chatcmpl-text",
            "created": 1234567890,
            "object": "chat.completion.chunk",
            "model": "gpt-4.1-mini",
            "choices": [
                {
                    "index": 0,
                    "delta": delta,
                    "finish_reason": None if delta else ("tool_calls" if tool else "stop"),
                }
            ],
        }
        yield f"data: {json.dumps(chunk)}\n\n"
    yield "data: [DONE]\n\n"


def anthropic_messages(tool):
    def event(kind, **data):
        return f"event: {kind}\ndata: {json.dumps({'type': kind, **data})}\n\n"

    yield event(
        "message_start",
        message={
            "id": "msg-tool" if tool else "msg-text",
            "type": "message",
            "role": "assistant",
            "model": "claude-sonnet-4-5",
            "content": [],
            "stop_reason": None,
            "stop_sequence": None,
            "usage": {"input_tokens": 12, "output_tokens": 1},
        },
    )
    block = (
        {"type": "tool_use", "id": CALL_ID, "name": TOOL, "input": {}}
        if tool
        else {"type": "text", "text": ""}
    )
    yield event("content_block_start", index=0, content_block=block)
    delta = (
        {"type": "input_json_delta", "partial_json": '{"size":2}'}
        if tool
        else {"type": "text_delta", "text": ANSWER}
    )
    yield event("content_block_delta", index=0, delta=delta)
    yield event("content_block_stop", index=0)
    yield event(
        "message_delta",
        delta={"stop_reason": "tool_use" if tool else "end_turn", "stop_sequence": None},
        usage={"output_tokens": 7},
    )
    yield event("message_stop")


@pytest.mark.parametrize("provider", ["anthropic", "openai"])
async def test_native_streaming_tool_cycle_and_static_prefix(settings, provider, monkeypatch):
    calls = []

    def respond(content: bytes) -> str:
        calls.append(json.loads(content))
        frames = anthropic_messages if provider == "anthropic" else chat_completions
        return "".join(frames(len(calls) == 1))

    async with mock_provider_client(provider, respond, "text/event-stream") as transport:
        model = provider_model(provider, transport, monkeypatch)
        stub = BusinessStub()
        app = app_with_model(settings, model, stub)
        async with app.router.lifespan_context(app), http_client(app) as client:
            thread = await create_thread(client)
            _, events = await run(client, thread, "帮我看两条草稿和任务 69")

    assert events[-1]["type"] == "RUN_FINISHED", events[-1]
    assert {e["messageId"] for e in events if e["type"] == "TEXT_MESSAGE_CONTENT"} == {
        events[-1]["metadata"]["finalAnswerId"]
    }
    expected: dict[str, dict[str, int | str]] = {CALL_ID: {"size": 2}}
    paths = ["/task-drafts/page"]
    if provider == "openai":
        # A single SSE frame may carry argument fragments for parallel tools.
        expected["task_lookup"] = {"taskId": business_id(69)}
        paths.append(f"/tasks/{business_id(69)}")
    assert sorted((method, path) for method, path, *_ in stub.calls) == [
        ("GET", path) for path in paths
    ]
    assert "".join(e["delta"] for e in events if e["type"] == "TEXT_MESSAGE_CONTENT") == ANSWER
    for call_id, arguments in expected.items():
        group = [e for e in events if e.get("toolCallId") == call_id]
        kinds = [e["type"] for e in group if e["type"] != "TOOL_CALL_ARGS"]
        assert kinds == ["TOOL_CALL_START", "TOOL_CALL_END", "TOOL_CALL_RESULT"]
        assert (
            json.loads("".join(e["delta"] for e in group if e["type"] == "TOOL_CALL_ARGS"))
            == arguments
        )
    first, second = calls
    assert first["stream"] and second["stream"]
    assert first["tools"] == second["tools"]
    messages = second["messages"]
    assert first["messages"] == messages[: len(first["messages"])]
    user = next(m for m in messages if m["role"] == "user")
    assert "帮我看两条草稿" in str(user["content"])
    assert "createdAt" in str(user["content"]) and "+08:00" in str(user["content"])
    assert "verified" in str(user["content"])
    if provider == "anthropic":
        assert first["system"] == second["system"]
        assert first["system"][-1]["cache_control"]["type"] == "ephemeral"
        assert first["tools"][-1]["cache_control"]["type"] == "ephemeral"
        assert messages[-1]["content"][0]["tool_use_id"] == CALL_ID
        names = {tool["name"] for tool in first["tools"]}
    else:
        assert first["messages"][0] == messages[0]
        assert {m["tool_call_id"] for m in messages if m["role"] == "tool"} == expected.keys()
        names = {tool["function"]["name"] for tool in first["tools"]}
    assert {
        TOOL,
        "ls",
        "glob",
        "grep",
        "read_file",
        "show_ui",
        "ask_user",
        "list_canvases",
        "open_canvas",
        "get_canvas",
        "update_canvas",
    } <= names


@pytest.mark.parametrize("provider", ["openai", "anthropic"])
async def test_provider_sdk_encodes_both_user_and_tool_images(provider, monkeypatch):
    requests = []

    def respond(content: bytes) -> str:
        requests.append(json.loads(content))
        if provider == "anthropic":
            body = {
                "id": "msg_img",
                "type": "message",
                "role": "assistant",
                "model": "claude-sonnet-4-5",
                "content": [{"type": "text", "text": "看到了"}],
                "stop_reason": "end_turn",
                "usage": {"input_tokens": 12, "output_tokens": 3},
            }
        else:
            body = {
                "id": "resp_img",
                "object": "response",
                "created_at": 1234567890,
                "model": "gpt-4.1-mini",
                "status": "completed",
                "output": [
                    {
                        "id": "msg_img",
                        "type": "message",
                        "role": "assistant",
                        "status": "completed",
                        "content": [{"type": "output_text", "text": "看到了", "annotations": []}],
                    }
                ],
            }
        return json.dumps(body, ensure_ascii=False)

    async with mock_provider_client(provider, respond, "application/json") as transport:
        model = provider_model(
            provider,
            transport,
            monkeypatch,
            use_responses_api=True if provider == "openai" else None,
        )
        image: ImageContentBlock = {"type": "image", "mime_type": "image/png", "base64": PNG}
        result = await model.ainvoke(
            [
                HumanMessage(content_blocks=[{"type": "text", "text": "比较两张照片"}, image]),
                tool_call("read_user_avatar", {"userId": business_id(42)}, CALL_ID),
                ToolMessage(
                    content_blocks=[{"type": "text", "text": "已查看用户头像"}, image],
                    tool_call_id=CALL_ID,
                ),
            ]
        )
    assert result.text == "看到了"
    (body,) = requests
    if provider == "anthropic":
        user, _, reply = body["messages"]
        (tool,) = reply["content"]
        assert tool["type"] == "tool_result" and tool["tool_use_id"] == CALL_ID
        blocks = [user["content"][-1], tool["content"][-1]]
        assert all(block["type"] == "image" and block["source"]["data"] == PNG for block in blocks)
    else:
        user, _, reply = body["input"]
        assert reply["type"] == "function_call_output" and reply["call_id"] == CALL_ID
        blocks = [user["content"][-1], reply["output"][-1]]
        assert all(
            block["type"] == "input_image" and block["image_url"] == "data:image/png;base64," + PNG
            for block in blocks
        )


@pytest.mark.parametrize("partial", ["", "已经查到"])
async def test_model_failure_preserves_streamed_text_and_waits_for_continue(
    agent, monkeypatch, partial
):
    client, model, _ = agent
    thread = await create_thread(client)

    stream = type(model)._astream
    model.enqueue(AIMessage(content=partial))

    async def interrupted(*args, **kwargs):
        async for chunk in stream(*args, **kwargs):
            yield chunk
        raise TimeoutError("internal-provider-key")

    with monkeypatch.context() as patch:
        patch.setattr(type(model), "_astream", interrupted)
        _, events = await run(client, thread, "看看草稿")
    assert events[-1]["type"] == "RUN_ERROR" and events[-1]["code"] == "AGENT_RUN_FAILED"
    assert "internal-provider-key" not in str(events)
    assert len(model.calls) == 1
    assert "".join(e["delta"] for e in events if e["type"] == "TEXT_MESSAGE_CONTENT") == partial
    detail = await thread_detail(client, thread)
    assert "internal-provider-key" not in str(detail)
    assert detail["canContinue"]
    replies = [item["content"] for item in detail["timeline"] if item.get("role") == "assistant"]
    assert replies == ([partial] if partial else [])
    _, resumed = await run(client, thread, forwardedProps={"continue": True})
    assert finished(resumed)
    assert len(model.calls) == 2
    assert "internal-provider-key" not in str(model.calls[-1])
    assert [m.text for m in model.calls[-1] if isinstance(m, AIMessage)] == replies
