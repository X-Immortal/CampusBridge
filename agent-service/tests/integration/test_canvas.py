import asyncio
import json

import pytest
from langchain_core.messages import AIMessage, ToolMessage
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    answer,
    app_with_model,
    create_thread,
    http_client,
    paused_model,
    question_call,
    run,
    thread_detail,
    tool_call,
)
from support import auth_headers

INITIAL = {"location": "东门", "rewardAmount": 10}
CLIENT = {"location": "北门", "rewardAmount": 10}
UPDATED = {"location": "北门", "rewardAmount": 15}
EDITOR = {
    "surface_id": "draft",
    "components": [
        {"id": "root", "component": "Column", "children": ["editor", "label"]},
        {
            "id": "editor",
            "component": "TextField",
            "label": "地点",
            "value": {"path": "/fields/location"},
        },
        {
            "id": "label",
            "component": "Slider",
            "label": "报酬",
            "min": 0,
            "max": 50,
            "value": {"path": "/fields/rewardAmount"},
        },
    ],
    "data_model": {"fields": INITIAL},
}


def sync(values, revision=1, **kwargs):
    return {
        "a2uiClientDataModel": {"version": "v0.9.1", "surfaces": {"draft": {"fields": values}}},
        "canvasRevisions": {"draft": revision},
        **kwargs,
    }


def amount(value=15):
    return tool_call(
        "update_canvas",
        {"surface_id": "draft", "data_path": "/fields/rewardAmount", "value": value},
        "add",
    )


def frames(events):
    return [e["content"] for e in events if e.get("activityType") == "a2ui-surface"]


def dynamic(model, call=-1):
    context = next(m.text for m in model.calls[call] if m.text.startswith("当轮业务上下文"))
    return json.loads(context.split("\n", 1)[1])["canvases"]["draft"]


def data(canvas):
    return canvas["operations"][-1]["updateDataModel"]["value"]["fields"]


async def open_editor(client, model, thread):
    model.enqueue(tool_call("open_canvas", EDITOR, "open"))
    _, events = await run(client, thread, "一起编辑")
    assert events[-1]["outcome"]["type"] == "success", events
    (frame,) = frames(events)
    assert frame["presentation"] == "canvas" and frame["revision"] == 1
    create, components, initial = frame["a2ui_operations"]
    assert create["version"] == "v0.9.1"
    assert create["createSurface"]["sendDataModel"] is True
    assert components["updateComponents"]["components"] == EDITOR["components"]
    assert initial["updateDataModel"]["value"] == EDITOR["data_model"]


async def test_user_edits_and_agent_patches_survive_restart_before_saving(settings):
    model, stub = ScriptedModel(), BusinessStub()
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        await open_editor(client, model, thread)
        model.enqueue(amount())
        _, events = await run(client, thread, "报酬再加五块", forwardedProps=sync(CLIENT))
        assert events[-1]["outcome"]["type"] == "success", events
        assert dynamic(model, -2)["data"]["fields"] == CLIENT
        assert dynamic(model)["data"]["fields"] == UPDATED
        posted, patch = frames(events)
        assert posted["revision"] == patch["baseRevision"] == 2
        assert patch["revision"] == 3
        assert patch["a2ui_operations"] == [
            {
                "version": "v0.9.1",
                "updateDataModel": {
                    "surfaceId": "draft",
                    "path": "/fields/rewardAmount",
                    "value": 15,
                },
            }
        ]
        assert not stub.calls
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        detail = await thread_detail(client, thread)
        assert not any(i["kind"] == "surface" for i in detail["timeline"])
        (editor,) = detail["canvases"]
        assert data(editor) == UPDATED and editor["revision"] == 3
        assert (await run(client, thread, "覆盖", forwardedProps=sync(CLIENT)))[
            0
        ].status_code == 409
        assert not stub.calls
        model.enqueue(tool_call("create_task_draft", UPDATED, "save"))
        _, saved = await run(client, thread, "保存")
        assert saved[-1]["outcome"]["type"] == "success", saved
        assert stub.drafts[100]["location"] == "北门" and stub.drafts[100]["rewardAmount"] == 15


@pytest.mark.parametrize("action", [True, False])
async def test_canvas_sync_on_component_action_and_continue(agent, action):
    client, model, stub = agent
    thread = await create_thread(client)
    await open_editor(client, model, thread)
    edited = {**CLIENT, "description": "帮我检查示例 Bearer eyJdemo.payload.example 的格式"}
    extra = (
        {
            "userAction": {
                "name": "preview",
                "surfaceId": "draft",
                "sourceComponentId": "editor",
                "context": {"description": edited["description"]},
            }
        }
        if action
        else {"continue": True}
    )
    _, events = await run(client, thread, forwardedProps=sync(edited, **extra))
    assert events[-1]["outcome"]["type"] == "success", events
    assert dynamic(model)["data"]["fields"] == edited
    state = await thread_detail(client, thread)
    assert data(state["canvases"][0]) == edited
    replies = [m["payload"] for m in state["timeline"] if m["kind"] == "form_reply"]
    assert replies == ([extra["userAction"]] if action else [])
    assert not stub.calls


async def test_canvas_preserves_model_defined_fields_and_json_types(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    await open_editor(client, model, thread)
    values = {**INITIAL, "selection": {"value": 1, "notes": ["东门碰头"]}}
    await run(client, thread, "我的选择", forwardedProps=sync(values))
    values["selection"]["value"] = True
    response, _ = await run(client, thread, "调整选择", forwardedProps=sync(values, 2))
    assert response.status_code == 200
    (editor,) = (await thread_detail(client, thread))["canvases"]
    assert editor["revision"] == 3
    assert data(editor)["selection"]["value"] is True
    assert dynamic(model)["data"]["fields"] == values


async def test_parallel_changes_keep_both_canvas_fields(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    await open_editor(client, model, thread)
    model.enqueue(
        AIMessage(
            content="",
            tool_calls=[
                {
                    "name": "update_canvas",
                    "id": key,
                    "args": {
                        "surface_id": "draft",
                        "data_path": f"/fields/{key}",
                        "value": value,
                    },
                }
                for key, value in UPDATED.items()
            ],
        )
    )
    _, events = await run(client, thread, "改到北门，报酬加五块")
    assert events[-1]["outcome"]["type"] == "success", events
    assert sorted(f["revision"] for f in frames(events)) == [2, 3]
    (editor,) = (await thread_detail(client, thread))["canvases"]
    assert data(editor) == UPDATED and editor["revision"] == 3
    assert dynamic(model)["data"]["fields"] == UPDATED


async def test_canvas_can_close_reopen_and_change_structure(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    await open_editor(client, model, thread)
    path = f"{PREFIX}/threads/{thread}/canvases/draft"
    close = {"revision": 1, "open": False, "data": {"fields": CLIENT}}
    assert (await client.patch(path, json=close, headers=auth_headers(202))).status_code == 404
    closed = await client.patch(path, json=close, headers=auth_headers())
    assert closed.status_code == 200, closed.text
    assert not closed.json()["data"]["open"]
    assert (await client.patch(path, json=close, headers=auth_headers())).status_code == 409
    model.enqueue(amount())
    _, events = await run(client, thread, "试一下")
    assert frames(events) == [] and dynamic(model) == {"closed": True}
    model.enqueue(
        tool_call("open_canvas", {"surface_id": "draft"}, "reopen"),
        tool_call(
            "update_canvas",
            {
                "surface_id": "draft",
                "components": [{"id": "label", "component": "Text", "text": "送达地点"}],
            },
            "label",
        ),
    )
    _, events = await run(client, thread, "重新打开，改改标题")
    reopened, patch = frames(events)
    assert len(reopened["a2ui_operations"]) == 3 and len(patch["a2ui_operations"]) == 1
    assert "updateComponents" in patch["a2ui_operations"][0]
    detail = await thread_detail(client, thread)
    assert data(detail["canvases"][0]) == CLIENT
    assert detail["canvases"][0]["open"] and "送达地点" in str(detail["canvases"][0])
    assert not stub.calls


async def test_canvas_replaces_children_and_rolls_back_an_invalid_batch(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    await open_editor(client, model, thread)
    root = {"id": "root", "component": "Column"}
    model.enqueue(
        tool_call(
            "update_canvas",
            {
                "surface_id": "draft",
                "components": [{**root, "children": ["missing"]}],
                "data_path": "/fields/location",
                "value": "错误的地点",
            },
            "invalid",
        ),
        tool_call(
            "update_canvas",
            {"surface_id": "draft", "components": [{**root, "children": ["editor"]}]},
            "replace",
        ),
    )
    _, events = await run(client, thread, "只保留编辑器")
    assert events[-1]["outcome"]["type"] == "success"
    failed = next(
        m for m in model.calls[-1] if isinstance(m, ToolMessage) and m.tool_call_id == "invalid"
    )
    assert failed.status == "error" and "missing" in failed.text
    (patch,) = frames(events)
    assert patch["revision"] == 2 and patch["baseRevision"] == 1
    (editor,) = (await thread_detail(client, thread))["canvases"]
    components = editor["operations"][1]["updateComponents"]["components"]
    assert [c["id"] for c in components] == ["root", "editor"]
    assert data(editor) == INITIAL
    model.enqueue(amount())
    _, events = await run(client, thread, "把报酬改成 15")
    assert frames(events)[0]["revision"] == 3
    assert dynamic(model)["data"]["fields"] == {**INITIAL, "rewardAmount": 15}


@pytest.mark.parametrize("resume", [False, True])
async def test_last_canvas_snapshot_wins_across_steer_and_continue(settings, resume):
    model, entered, release = paused_model(before_call=2)
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(25):
        thread = await create_thread(client)
        await open_editor(client, model, thread)
        path = f"{PREFIX}/threads/{thread}/runs/editing"

        async def steer(location):
            response = await client.post(
                f"{path}/steer",
                json={
                    "messages": [{"id": location, "role": "user", "content": location}],
                    "forwardedProps": sync({**INITIAL, "location": location}),
                },
                headers=auth_headers(),
            )
            assert response.status_code == 200, response.text

        running = asyncio.create_task(run(client, thread, "核对地点", runId="editing"))
        await entered.wait()
        try:
            await steer("北门")
            if resume:
                assert (
                    await client.post(f"{path}/cancel", headers=auth_headers())
                ).status_code == 200
                _, stopped = await running
                assert stopped[-1]["code"] == "RUN_CANCELLED"
                expected = {**INITIAL, "location": "南门"}
                _, events = await run(
                    client, thread, forwardedProps=sync(expected, **{"continue": True})
                )
            else:
                await steer("东门")
                expected = INITIAL
                release.set()
                _, events = await running
        finally:
            release.set()
        assert events[-1]["outcome"]["type"] == "success"
        assert dynamic(model)["data"]["fields"] == expected
        (editor,) = (await thread_detail(client, thread))["canvases"]
        assert data(editor) == expected
        assert editor["revision"] == (2 if resume else 1)


@pytest.mark.parametrize("pause", ["stop", "question", "approval"])
async def test_steered_edits_reach_the_next_model_step_after_restart(settings, pause):
    model, entered, release = paused_model(before_call=2)
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(25):
        thread = await create_thread(client)
        await open_editor(client, model, thread)
        if pause == "question":
            model.enqueue(question_call())
        if pause == "approval":
            model.enqueue(tool_call("cancel_task", {"taskId": 69}))
        running = asyncio.create_task(run(client, thread, "核对地点", runId="editing"))
        await entered.wait()
        path = f"{PREFIX}/threads/{thread}/runs/editing"
        try:
            response = await client.post(
                f"{path}/steer",
                headers=auth_headers(),
                json={
                    "messages": [{"id": "u", "role": "user", "content": "按我改的地点"}],
                    "forwardedProps": sync(CLIENT),
                },
            )
            assert response.status_code == 200
            if pause == "stop":
                assert (
                    await client.post(f"{path}/cancel", headers=auth_headers())
                ).status_code == 200
        finally:
            release.set()
        _, events = await running
        if pause == "stop":
            assert events[-1]["code"] == "RUN_CANCELLED"
            follow_up = {"forwardedProps": {"continue": True}}
        else:
            reply = "照这个办" if pause == "question" else {"type": "reject"}
            follow_up = {"resume": answer(events, reply)}

    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        _, done = await run(client, thread, **follow_up)
        assert done[-1]["outcome"]["type"] == "success"
        assert dynamic(model)["data"]["fields"] == CLIENT
        assert sum(m.text.endswith("按我改的地点") for m in model.calls[-1]) == 1
        detail = await thread_detail(client, thread)
        assert data(detail["canvases"][0]) == CLIENT
        assert [i.get("content") for i in detail["timeline"]].count("按我改的地点") == 1
        await run(client, thread, "看一下")
        assert dynamic(model)["revision"] == 2


async def test_stop_during_canvas_sync_retains_the_edit_and_its_message(agent, monkeypatch):
    client, model, _ = agent
    thread = await create_thread(client)
    await open_editor(client, model, thread)
    entered, release = asyncio.Event(), asyncio.Event()

    async def pause(*args):
        entered.set()
        await release.wait()

    monkeypatch.setattr("campusbridge_agent.harness.control.emit_canvas", pause)
    async with asyncio.timeout(20):
        task = asyncio.create_task(
            run(client, thread, "按我改的地点", runId="editing", forwardedProps=sync(CLIENT))
        )
        await entered.wait()
        try:
            response = await client.post(
                f"{PREFIX}/threads/{thread}/runs/editing/cancel", headers=auth_headers()
            )
            assert response.status_code == 200
        finally:
            release.set()
        _, stopped = await task
    assert stopped[-1]["code"] == "RUN_CANCELLED"
    _, done = await run(client, thread, forwardedProps={"continue": True})
    assert done[-1]["outcome"]["type"] == "success"
    assert dynamic(model)["data"]["fields"] == CLIENT
    assert sum(m.text.endswith("按我改的地点") for m in model.calls[-1]) == 1


async def test_edits_on_a_partial_reply_survive_until_the_remaining_answer(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    await open_editor(client, model, thread)
    model.enqueue(
        AIMessage(
            content="", tool_calls=[question_call(key).tool_calls[0] for key in ("one", "two")]
        )
    )
    _, start = await run(client, thread, "分别问两个问题")
    _, partial = await run(
        client, thread, resume=answer(start, "第一条"), forwardedProps=sync(CLIENT)
    )
    assert len(partial[-1]["outcome"]["interrupts"]) == 1
    _, done = await run(client, thread, resume=answer(partial, "第二条"))
    assert done[-1]["outcome"]["type"] == "success"
    assert dynamic(model)["data"]["fields"] == CLIENT


@pytest.mark.parametrize("both_edit", [True, False])
async def test_concurrent_edit_in_steer_preserves_fields_and_exposes_conflicting_values(
    settings, both_edit
):
    model, entered, release = paused_model(before_call=2)
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(25):
        thread = await create_thread(client)
        await open_editor(client, model, thread)
        model.enqueue(amount())
        running = asyncio.create_task(run(client, thread, "加五块", runId="editing"))
        await entered.wait()
        try:
            values = {**CLIENT, "rewardAmount": 18} if both_edit else CLIENT
            request = {
                "forwardedProps": sync(values),
                "messages": [{"id": "u", "role": "user", "content": "我也改了"}],
            }
            response = await client.post(
                f"{PREFIX}/threads/{thread}/runs/editing/steer",
                json=request,
                headers=auth_headers(),
            )
            assert response.status_code == 200, response.text
        finally:
            release.set()
        _, events = await running
        assert events[-1]["outcome"]["type"] == "success", events
        expected = values if both_edit else UPDATED
        conflict = {"/fields/rewardAmount": {"user": 18, "assistant": 15}} if both_edit else {}
        assert dynamic(model)["data"]["fields"] == expected
        assert dynamic(model)["conflicts"] == conflict
        assert frames(events)[-1]["conflicts"] == conflict
        (editor,) = (await thread_detail(client, thread))["canvases"]
        assert data(editor) == expected and editor["conflicts"] == conflict

        if both_edit:
            model.enqueue(amount(20))
            _, blocked = await run(
                client, thread, "看看这两个值", forwardedProps=sync(expected, editor["revision"])
            )
            assert frames(blocked) == []
            result = await client.patch(
                f"{PREFIX}/threads/{thread}/canvases/draft",
                json={"revision": editor["revision"], "open": True, "data": {"fields": UPDATED}},
                headers=auth_headers(),
            )
            assert result.status_code == 200, result.text
            chosen = result.json()["data"]
            assert data(chosen) == UPDATED and chosen["conflicts"] == {}


async def test_each_inline_view_is_immutable_and_remains_in_history(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    calls = [
        tool_call(
            "show_ui",
            {
                "surface_id": "card",
                "data_model": {},
                "components": [{"id": "root", "component": "Text", "text": str(index)}],
            },
            f"view{index}",
        ).tool_calls[0]
        for index in range(14)
    ]
    model.enqueue(AIMessage(content="", tool_calls=calls))
    _, events = await run(client, thread, "比较这几件事")
    views = frames(events)
    assert len(views) == 14 and len({i["surfaceId"] for i in views}) == 14
    assert all(
        i["presentation"] == "inline"
        and not i["a2ui_operations"][0]["createSurface"]["sendDataModel"]
        for i in views
    )
    detail = await thread_detail(client, thread)
    assert len([i for i in detail["timeline"] if i["kind"] == "surface"]) == 14
    assert detail["canvases"] == []
    invalid = {"a2uiClientDataModel": {"surfaces": {"card": {"x": 1}}}}
    assert (await run(client, thread, "修改", forwardedProps=invalid))[0].status_code == 409
    assert not stub.calls


async def test_partial_show_ui_emits_progress_before_final_component_and_keeps_one_snapshot(
    settings,
):
    from langchain_core.messages import AIMessageChunk
    from langchain_core.outputs import ChatGenerationChunk

    class Streaming(ScriptedModel):
        async def _astream(self, messages, stop=None, run_manager=None, **kwargs):
            if self.calls:
                async for chunk in super()._astream(messages, stop, run_manager, **kwargs):
                    yield chunk
                return
            self._next(messages)
            parts = [
                '{"surface_id":"recommend","components":[{"id":"root","component":"Column","children":["a","b"]}',
                ',{"id":"a","component":"Text","text":"第一项"}',
                ',{"id":"b","component":"Text","text":"第二项"}],"data_model":{}}',
            ]
            for i, part in enumerate(parts):
                yield ChatGenerationChunk(
                    message=AIMessageChunk(
                        content="",
                        tool_call_chunks=[
                            {
                                "name": "show_ui" if i == 0 else None,
                                "id": "streaming" if i == 0 else None,
                                "args": part,
                                "index": 0,
                            }
                        ],
                    )
                )
                await asyncio.sleep(0.01)

    app = app_with_model(settings, Streaming(), BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "推荐两件")
        assert events[-1]["outcome"]["type"] == "success", events
        args = json.loads("".join(e["delta"] for e in events if e["type"] == "TOOL_CALL_ARGS"))
        assert args["surface_id"] == "recommend"
        previews = [
            event
            for event in events
            if event.get("activityType") == "a2ui-surface" and event["content"].get("building")
        ]
        assert previews and "第一项" in str(previews) and "第二项" not in str(previews), events
        assert events.index(previews[-1]) < next(
            i
            for i, e in enumerate(events)
            if e["type"] == "TOOL_CALL_ARGS" and "第二项" in e["delta"]
        )
        final = frames(events)[-1]
        assert not final["building"] and "第二项" in str(final)
        detail = await thread_detail(client, thread)
        (kept,) = [item for item in detail["timeline"] if item["kind"] == "surface"]
        assert kept["operations"] == final["a2ui_operations"]
