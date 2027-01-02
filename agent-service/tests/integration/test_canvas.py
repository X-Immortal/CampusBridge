import asyncio
import json
from uuid import UUID

import pytest
from langchain_core.messages import AIMessage, ToolMessage
from scripted import (
    PREFIX,
    BusinessStub,
    ScriptedModel,
    answer,
    app_with_model,
    create_thread,
    finished,
    http_client,
    paused_model,
    question_call,
    run,
    thread_detail,
    tool_call,
)
from support import auth_headers, business_id

from campusbridge_agent.harness.state import graph_config

INITIAL = {"location": "东门", "rewardAmount": 10}
CLIENT = {"location": "北门", "rewardAmount": 10}
UPDATED = {"location": "北门", "rewardAmount": 15}
FORM = {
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


EDITOR = {**FORM, "title": "代取任务", "summary": "填写取件地点与报酬。"}


def sync(draft, values, revision=1, **kwargs):
    return {
        "a2uiClientDataModel": {"version": "v0.9.1", "surfaces": {draft: {"fields": values}}},
        "canvasRevisions": {draft: revision},
        **kwargs,
    }


def amount(draft, revision, value=15):
    return tool_call(
        "update_canvas",
        {
            "surface_id": draft,
            "revision": revision,
            "data_path": "/fields/rewardAmount",
            "value": value,
        },
        "add",
    )


def frames(events):
    return [e["content"] for e in events if e.get("activityType") == "a2ui-surface"]


def control_canvas(model, draft):
    source = next(m for m in reversed(model.calls[-1]) if m.response_metadata.get("control"))
    return json.loads(source.text.split("\n", 1)[0])["canvases"][draft]


def message_canvas(model, text, surface):
    (header,) = [m.text.split("\n", 1)[0] for m in model.calls[-1] if "\n" + text in m.text]
    return json.loads(header)["canvases"][surface]


def data(canvas):
    return canvas["operations"][-1]["updateDataModel"]["value"]["fields"]


async def open_editor(client, model, thread):
    model.enqueue(tool_call("open_canvas", EDITOR, "open"))
    _, events = await run(client, thread, "一起编辑")
    assert finished(events), events
    (frame,) = frames(events)
    assert frame["presentation"] == "canvas" and frame["revision"] == 1
    assert frame["title"] == EDITOR["title"] and frame["summary"] == EDITOR["summary"]
    create, components, initial = frame["a2ui_operations"]
    assert create["version"] == "v0.9.1"
    assert create["createSurface"]["sendDataModel"] is True
    assert components["updateComponents"]["components"] == EDITOR["components"]
    assert initial["updateDataModel"]["value"] == EDITOR["data_model"]
    return frame["surfaceId"]


def canvas_url(thread, surface):
    return f"{PREFIX}/threads/{thread}/canvases/{surface}"


async def read_canvas(client, thread, surface):
    response = await client.get(canvas_url(thread, surface), headers=auth_headers())
    assert response.status_code == 200, response.text
    return response.json()["data"]


async def change_canvas(client, thread, draft, revision, **changes):
    response = await client.patch(
        canvas_url(thread, draft), json={"revision": revision, **changes}, headers=auth_headers()
    )
    assert response.status_code == 200, response.text
    return response.json()["data"]


def receipt(model, call_id):
    return next(
        message
        for message in model.calls[-1]
        if isinstance(message, ToolMessage) and message.tool_call_id == call_id
    )


async def test_canvas_tools_keep_matching_stream_and_history_receipts(surface_id, agent):
    draft = surface_id
    client, model, _ = agent
    thread = await create_thread(client)
    model.enqueue(
        tool_call("open_canvas", EDITOR, "open"),
        tool_call("get_canvas", {"surface_id": draft}, "read"),
        amount(draft, 1),
    )
    _, events = await run(client, thread, "打开并修改草稿")
    assert finished(events)
    items = (await thread_detail(client, thread))["timeline"]
    calls = [i for i in items if i["kind"] == "tool_call"]
    assert [i["name"] for i in calls] == ["open_canvas", "get_canvas", "update_canvas"]
    assert all(i["arguments"] == {} for i in calls)
    live = [
        (e["toolCallId"], e["metadata"]["status"], e["content"])
        for e in events
        if e["type"] == "TOOL_CALL_RESULT"
    ]
    history = [
        (i["toolCallId"], i["status"], i["content"]) for i in items if i["kind"] == "tool_result"
    ]
    assert live == history == [(key, "success", "{}") for key in ("open", "read", "add")]
    assert "operations" in json.loads(receipt(model, "read").text)


async def test_saved_canvas_and_model_patch_survive_restart_without_a_checkpoint(settings):
    model, stub = ScriptedModel(), BusinessStub()
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        draft = await open_editor(client, model, thread)
        saved = await change_canvas(client, thread, draft, 1, data={"fields": CLIENT})
        assert saved["open"] and saved["revision"] == 2
        model.enqueue(amount(draft, 2))
        _, events = await run(client, thread, "报酬再加五块", forwardedProps=sync(draft, CLIENT, 2))
        assert finished(events), events
        assert message_canvas(model, "报酬再加五块", draft) == {
            "revision": 2,
            "data": {"fields": CLIENT},
        }
        (patch,) = frames(events)
        assert patch["open"] and patch["baseRevision"] == 2 and patch["revision"] == 3
        assert patch["a2ui_operations"] == [
            {
                "version": "v0.9.1",
                "updateDataModel": {
                    "surfaceId": draft,
                    "path": "/fields/rewardAmount",
                    "value": 15,
                },
            }
        ]
        result = json.loads(receipt(model, "add").text)
        assert result["operations"] == patch["a2ui_operations"] and result["revision"] == 3
        assert not stub.calls
        snapshot = await app.state.services.graph.aget_state(graph_config(thread))
        assert "canvases" not in snapshot.values
        await app.state.services.database.checkpointer.adelete_thread(thread)

    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        detail = await thread_detail(client, thread)
        assert not detail["timeline"]
        editor = detail["activeCanvas"]
        assert editor == await read_canvas(client, thread, draft)
        assert data(editor) == UPDATED and editor["revision"] == 3
        model.enqueue(tool_call("get_canvas", {"surface_id": draft}, "read"))
        _, events = await run(client, thread, "看看当前编辑区")
        assert not frames(events) and not stub.calls
        assert json.loads(receipt(model, "read").text) == editor

        model.enqueue(tool_call("create_task_draft", UPDATED, "save"))
        _, saved = await run(client, thread, "保存到草稿箱")
        assert finished(saved), saved
        assert (
            stub.drafts[business_id(100)]["location"] == "北门"
            and stub.drafts[business_id(100)]["rewardAmount"] == 15
        )


async def test_action_and_continue_carry_context_without_writing_canvas(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    draft = await open_editor(client, model, thread)
    saved = await change_canvas(client, thread, draft, 1, data={"fields": CLIENT})
    action = {
        "name": "preview",
        "surfaceId": draft,
        "sourceComponentId": "editor",
        "context": {"location": INITIAL["location"]},
    }
    model.enqueue(question_call())
    _, events = await run(client, thread, forwardedProps=sync(draft, INITIAL, 1, userAction=action))
    assert not frames(events)
    assert message_canvas(model, "界面操作数据", draft) == {
        "revision": 1,
        "data": {"fields": INITIAL},
    }
    assert not (await thread_detail(client, thread))["canContinue"]
    stopped = await client.post(f"{PREFIX}/threads/{thread}/stop", headers=auth_headers())
    assert stopped.json()["data"]["cancelled"]
    _, events = await run(
        client, thread, forwardedProps=sync(draft, CLIENT, 2, **{"continue": True})
    )
    assert finished(events)
    assert not frames(events)
    assert control_canvas(model, draft) == {"revision": 2, "data": {"fields": CLIENT}}
    state = await thread_detail(client, thread)
    assert state["activeCanvas"] == {
        **saved,
        "operations": (await read_canvas(client, thread, draft))["operations"],
    }
    assert [m["payload"] for m in state["timeline"] if m["kind"] == "form_reply"] == [action]


async def test_whole_data_replacement_and_independent_open_state(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    draft = await open_editor(client, model, thread)
    first = await change_canvas(client, thread, draft, 1, open=False)
    assert "operations" not in first and not first["open"] and first["revision"] == 1
    original = await read_canvas(client, thread, draft)
    assert data(original) == INITIAL
    values = {"selection": {"value": True, "notes": ["东门碰头", 1, None]}}
    result = await change_canvas(client, thread, draft, 1, data=values)
    assert "operations" not in result
    assert not result["open"]
    reopened = await change_canvas(client, thread, draft, 2, open=True)
    assert reopened["open"] and reopened["operations"][:2] == original["operations"][:2]
    assert reopened["operations"][-1]["updateDataModel"]["value"] == values
    assert result["revision"] == reopened["revision"] == 2
    cleared = await change_canvas(client, thread, draft, 2, data={})
    assert cleared["revision"] == 3 and "operations" not in cleared
    for body in ({"revision": 3}, {"revision": 3, "changes": []}, {"open": False}):
        response = await client.patch(canvas_url(thread, draft), json=body, headers=auth_headers())
        assert response.status_code == 400
    assert (await read_canvas(client, thread, draft))["operations"][-1]["updateDataModel"][
        "value"
    ] == {}


async def test_one_of_two_concurrent_saves_wins_even_on_different_fields(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    draft = await open_editor(client, model, thread)
    responses = await asyncio.gather(
        *(
            client.patch(
                canvas_url(thread, draft),
                json={"revision": 1, "data": {"fields": fields}},
                headers=auth_headers(),
            )
            for fields in (CLIENT, {**INITIAL, "rewardAmount": 15})
        )
    )
    saved, rejected = sorted(responses, key=lambda response: response.status_code)
    assert saved.status_code == 200
    assert rejected.status_code == 409 and rejected.json()["code"] == "BUSINESS_CONFLICT"
    latest = await read_canvas(client, thread, draft)
    assert {k: v for k, v in latest.items() if k != "operations"} == saved.json()["data"]
    assert latest["revision"] == 2
    assert data(latest) in (CLIENT, {**INITIAL, "rewardAmount": 15})

    model.enqueue(amount(draft, 1), tool_call("get_canvas", {"surface_id": draft}, "read"))
    _, events = await run(client, thread, "调整报酬")
    assert not frames(events)
    assert receipt(model, "add").status == "error"
    assert "BUSINESS_CONFLICT" in receipt(model, "add").text
    assert json.loads(receipt(model, "read").text) == latest


async def test_canvas_is_scoped_to_an_owned_active_thread(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    draft = await open_editor(client, model, thread)
    path = canvas_url(thread, draft)
    assert (await client.get(path, headers=auth_headers(business_id(202)))).status_code == 404
    edit = {"revision": 1, "open": False}
    assert (
        await client.patch(path, headers=auth_headers(business_id(202)), json=edit)
    ).status_code == 404
    other = await create_thread(client)
    assert (await client.get(canvas_url(other, draft), headers=auth_headers())).status_code == 404
    second = await open_editor(client, model, other)
    await change_canvas(client, other, second, 1, data={"fields": CLIENT})
    assert data(await read_canvas(client, thread, draft)) == INITIAL
    await client.delete(f"{PREFIX}/threads/{thread}", headers=auth_headers())
    assert (await client.get(path, headers=auth_headers())).status_code == 404
    assert (await client.patch(path, headers=auth_headers(), json=edit)).status_code == 404
    assert data(await read_canvas(client, other, second)) == CLIENT


async def test_canvas_requires_title_and_summary_only_on_creation(surface_id, agent):
    draft = surface_id
    client, model, _ = agent
    thread = await create_thread(client)
    model.enqueue(
        tool_call("open_canvas", {**FORM, "title": "草稿"}, "no_summary"),
        tool_call("open_canvas", {**FORM, "summary": "填写地点"}, "no_title"),
        tool_call("open_canvas", {**EDITOR, "title": "   "}, "blank"),
        tool_call("open_canvas", EDITOR, "created"),
        tool_call("open_canvas", {"surface_id": draft}, "select"),
    )
    _, events = await run(client, thread, "新建草稿再选中它")
    for call in ("no_summary", "no_title", "blank"):
        assert receipt(model, call).status == "error"
    created, selected = frames(events)
    assert created == selected and selected["revision"] == 1


async def test_canvas_directory_and_description_updates(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    draft = await open_editor(client, model, thread)
    other = await create_thread(client)
    model.enqueue(
        tool_call("show_ui", FORM, "inline"),
        tool_call("list_canvases", {}, "empty"),
    )
    await run(client, other, "查看画布")
    assert json.loads(receipt(model, "empty").text) == {"canvases": []}
    saved = await change_canvas(client, thread, draft, 1, open=False)
    info = {"title": "送件安排", "summary": "确认送件地点和报酬。"}
    model.enqueue(
        tool_call("update_canvas", {"surface_id": draft, "revision": 1, **info}, "rename"),
        tool_call("update_canvas", {"surface_id": draft, "revision": 1, "title": "过期"}, "stale"),
        tool_call("list_canvases", {}, "directory"),
        tool_call("get_canvas", {"surface_id": draft}, "read"),
    )
    _, events = await run(client, thread, "调整标题和摘要，再查看画布列表")
    (patch,) = frames(events)
    assert patch["baseRevision"] == 1 and patch["a2ui_operations"] == []
    assert patch["title"] == info["title"] and patch["summary"] == info["summary"]
    assert "BUSINESS_CONFLICT" in receipt(model, "stale").text
    item = {**info, "surfaceId": draft, "revision": 2, "open": False}
    assert json.loads(receipt(model, "directory").text) == {"canvases": [item]}
    assert "operations" not in saved
    expected = await read_canvas(client, thread, draft)
    assert json.loads(receipt(model, "read").text) == expected
    detail = await thread_detail(client, thread)
    assert detail["activeCanvas"] is None
    assert detail["canvases"] == [{"surfaceId": draft, "revision": 2, **info}]


async def test_reopen_keeps_fields_and_publishes_component_updates(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    draft = await open_editor(client, model, thread)
    await change_canvas(client, thread, draft, 1, data={"fields": CLIENT}, open=False)
    model.enqueue(
        tool_call("open_canvas", {"surface_id": draft}, "reopen"),
        tool_call(
            "update_canvas",
            {
                "surface_id": draft,
                "revision": 2,
                "components": [{"id": "label", "component": "Text", "text": "送达地点"}],
            },
            "label",
        ),
    )
    _, events = await run(client, thread, "重新打开，改改标题")
    reopened, patch = frames(events)
    assert reopened["open"] and reopened["revision"] == patch["baseRevision"] == 2
    assert len(reopened["a2ui_operations"]) == 3 and len(patch["a2ui_operations"]) == 1
    assert "updateComponents" in patch["a2ui_operations"][0]
    editor = await read_canvas(client, thread, draft)
    assert data(editor) == CLIENT and editor["revision"] == 3
    assert editor["open"] and "送达地点" in str(editor)


async def test_invalid_creation_allows_retry(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    invalid = {
        **EDITOR,
        "components": [{"id": "root", "component": "Column", "children": ["missing"]}],
    }
    model.enqueue(
        tool_call("open_canvas", invalid, "invalid"), tool_call("open_canvas", EDITOR, "retry")
    )
    _, events = await run(client, thread, "创建编辑区")
    assert receipt(model, "invalid").status == "error"
    assert receipt(model, "retry").status == "success"
    assert [
        (e["toolCallId"], e["metadata"]["status"])
        for e in events
        if e["type"] == "TOOL_CALL_RESULT"
    ] == [("invalid", "error"), ("retry", "success")]
    (created,) = frames(events)
    assert created["revision"] == 1


async def test_canvas_replaces_children_and_rolls_back_an_invalid_batch(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    draft = await open_editor(client, model, thread)
    root = {"id": "root", "component": "Column"}
    model.enqueue(
        tool_call(
            "update_canvas",
            {
                "surface_id": draft,
                "revision": 1,
                "components": [{**root, "children": ["missing"]}],
                "data_path": "/fields/location",
                "value": "错误的地点",
            },
            "invalid",
        ),
        tool_call(
            "update_canvas",
            {
                "surface_id": draft,
                "revision": 1,
                "components": [{**root, "children": ["editor"]}],
            },
            "replace",
        ),
    )
    _, events = await run(client, thread, "只保留编辑器")
    assert finished(events)
    failed = next(
        m for m in model.calls[-1] if isinstance(m, ToolMessage) and m.tool_call_id == "invalid"
    )
    assert failed.status == "error" and "missing" in failed.text
    (patch,) = frames(events)
    assert patch["revision"] == 2 and patch["baseRevision"] == 1
    editor = (await thread_detail(client, thread))["activeCanvas"]
    components = editor["operations"][1]["updateComponents"]["components"]
    assert [c["id"] for c in components] == ["root", "editor"]
    assert data(editor) == INITIAL
    model.enqueue(amount(draft, 2))
    _, events = await run(client, thread, "把报酬改成 15")
    assert frames(events)[0]["revision"] == 3
    assert data(await read_canvas(client, thread, draft)) == {**INITIAL, "rewardAmount": 15}


async def test_canvas_is_read_only_until_all_questions_end_or_stop(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    draft = await open_editor(client, model, thread)
    model.enqueue(
        AIMessage(content="", tool_calls=[question_call(k).tool_calls[0] for k in ("a", "b")])
    )
    _, events = await run(client, thread, "核对地点", forwardedProps=sync(draft, INITIAL))
    reply = answer(events, "按原地点")
    invalid, _ = await run(client, thread, resume=reply, forwardedProps=sync(draft, CLIENT))
    assert invalid.status_code == 400
    _, partial = await run(client, thread, resume=reply)
    assert len(partial[-1]["outcome"]["interrupts"]) == 1
    response = await client.patch(
        canvas_url(thread, draft),
        json={"revision": 1, "data": {"fields": CLIENT}},
        headers=auth_headers(),
    )
    assert response.status_code == 409 and response.json()["code"] == "INTERRUPT_PENDING"
    assert data(await read_canvas(client, thread, draft)) == INITIAL
    response = await client.post(f"{PREFIX}/threads/{thread}/stop", headers=auth_headers())
    assert response.json()["data"]["cancelled"]
    await change_canvas(client, thread, draft, 1, data={"fields": CLIENT})
    assert data(await read_canvas(client, thread, draft)) == CLIENT


@pytest.mark.parametrize("pause", ["stop", "question", "approval"])
async def test_canvas_access_follows_thread_state_across_restart_and_steer(settings, pause):
    model, entered, release = paused_model(before_call=2)
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(20):
        thread = await create_thread(client)
        draft = await open_editor(client, model, thread)
        await change_canvas(client, thread, draft, 1, data={"fields": CLIENT})
        if pause == "question":
            model.enqueue(question_call())
        if pause == "approval":
            model.enqueue(tool_call("cancel_task", {"taskId": business_id(69)}))
        running = asyncio.create_task(run(client, thread, "核对地点", runId="editing"))
        await entered.wait()
        path = f"{PREFIX}/threads/{thread}"
        try:
            assert data(await read_canvas(client, thread, draft)) == CLIENT
            response = await client.patch(
                canvas_url(thread, draft),
                json={"revision": 2, "open": False},
                headers=auth_headers(),
            )
            assert response.status_code == 409 and response.json()["code"] == "RUN_ALREADY_ACTIVE"
            response = await client.post(
                f"{path}/steer",
                headers=auth_headers(),
                json={
                    "messages": [{"id": "u", "role": "user", "content": "按我改的地点"}],
                    "forwardedProps": sync(draft, CLIENT, 2),
                },
            )
            assert response.status_code == 200
            if pause == "stop":
                assert (
                    await client.post(f"{path}/stop", headers=auth_headers())
                ).status_code == 200
        finally:
            release.set()
        _, events = await running
        if pause == "stop":
            assert events[-1]["code"] == "RUN_CANCELLED"
            resume = None
        else:
            reply = "照这个办" if pause == "question" else {"type": "reject"}
            resume = answer(events, reply)

    model = ScriptedModel()
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        if resume:
            response = await client.patch(
                canvas_url(thread, draft),
                json={"revision": 2, "open": False},
                headers=auth_headers(),
            )
            assert response.status_code == 409 and response.json()["code"] == "INTERRUPT_PENDING"
            _, done = await run(client, thread, resume=resume)
            assert not any(m.response_metadata.get("control") for m in model.calls[-1])
        else:
            await change_canvas(client, thread, draft, 2, open=False)
            _, done = await run(client, thread, forwardedProps={"continue": True})
        assert finished(done) and not frames(done)
        assert message_canvas(model, "按我改的地点", draft)["data"]["fields"] == CLIENT
        detail = await thread_detail(client, thread)
        assert detail["executionState"] == "idle"
        assert [i.get("content") for i in detail["timeline"]].count("按我改的地点") == 1
        saved = await read_canvas(client, thread, draft)
        assert detail["activeCanvas"] == (saved if resume else None)
        assert data(saved) == CLIENT and saved["open"] == bool(resume)
        south = {**CLIENT, "location": "南门"}
        changed = await change_canvas(
            client, thread, draft, saved["revision"], data={"fields": south}, open=True
        )
        assert changed["open"] and data(changed) == south


async def test_multiple_canvases_and_independent_revisions(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    draft = await open_editor(client, model, thread)
    second = {
        "title": "对比表",
        "summary": "比较候选方案。",
        "components": [{"id": "root", "component": "Text", "text": {"path": "/name"}}],
        "data_model": {"name": "甲"},
    }
    model.enqueue(tool_call("open_canvas", second, "create_comparison"))
    _, opened = await run(client, thread, "再做个对比表")
    second_id = frames(opened)[0]["surfaceId"]
    props = sync(draft, INITIAL)
    props["a2uiClientDataModel"]["surfaces"][second_id] = second["data_model"]
    props["canvasRevisions"][second_id] = 1
    response, _ = await run(client, thread, "提交两份画布", forwardedProps=props)
    assert response.status_code == 400
    del props["a2uiClientDataModel"]["surfaces"][draft]
    del props["canvasRevisions"][draft]
    model.enqueue(
        tool_call(
            "update_canvas",
            {"surface_id": second_id, "revision": 1, "data_path": "/name", "value": "乙"},
            "change",
        )
    )
    _, events = await run(client, thread, "只调整对比表", forwardedProps=props)
    (frame,) = frames(events)
    assert frame["surfaceId"] == second_id
    assert message_canvas(model, "只调整对比表", second_id)["data"] == second["data_model"]
    detail = await thread_detail(client, thread)
    by_id = {item["surfaceId"]: item for item in detail["canvases"]}
    assert set(by_id) == {draft, second_id}
    assert all(
        set(item) == {"surfaceId", "revision", "title", "summary"} for item in by_id.values()
    )
    comparison = detail["activeCanvas"]
    assert comparison["open"] and comparison["surfaceId"] == second_id
    assert comparison["revision"] == 2
    assert comparison["operations"][-1]["updateDataModel"]["value"] == {"name": "乙"}
    assert (
        by_id[draft]["revision"] == 1 and data(await read_canvas(client, thread, draft)) == INITIAL
    )
    older = await client.get(
        f"{PREFIX}/threads/{thread}",
        params={"before": detail["timeline"][-1]["itemId"], "limit": 1},
        headers=auth_headers(),
    )
    page = older.json()["data"]
    assert set(page) == {"timeline", "hasMore", "nextBefore"}
    assert page["timeline"] == detail["timeline"][-2:-1]


async def test_switching_preserves_content_versions_and_stale_close_keeps_current_canvas(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    draft = await open_editor(client, model, thread)
    model.enqueue(tool_call("open_canvas", EDITOR, "second"))
    _, opened = await run(client, thread, "另开一份")
    second_id = frames(opened)[0]["surfaceId"]
    await change_canvas(client, thread, draft, 1, open=False)
    assert (await read_canvas(client, thread, second_id))["open"]
    assert (await change_canvas(client, thread, draft, 1, open=True))["open"]
    assert not (await read_canvas(client, thread, second_id))["open"]
    stale = await client.patch(
        canvas_url(thread, second_id), json={"revision": 2, "open": True}, headers=auth_headers()
    )
    assert stale.status_code == 409
    assert (await read_canvas(client, thread, draft))["open"]

    model.enqueue(
        tool_call("open_canvas", {"surface_id": second_id}, "switch"),
        tool_call("list_canvases", {}, "list"),
    )
    _, events = await run(client, thread, "切回第二份")
    assert frames(events)[0]["revision"] == 1
    items = json.loads(receipt(model, "list").text)["canvases"]
    assert [(item["surfaceId"], item["open"]) for item in items] == [
        (draft, False),
        (second_id, True),
    ]
    for item in items:
        assert item["revision"] == 1
        assert data(await read_canvas(client, thread, item["surfaceId"])) == INITIAL


async def test_inline_snapshot_survives_stop_before_reference_and_restart(settings):
    model, entered, release = paused_model(before_call=1)
    model.enqueue(tool_call("show_ui", FORM, "form"))
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client, asyncio.timeout(20):
        thread = await create_thread(client)
        running = asyncio.create_task(run(client, thread, "展示表单"))
        await entered.wait()
        try:
            response = await client.post(f"{PREFIX}/threads/{thread}/stop", headers=auth_headers())
            assert response.json()["data"]["cancelled"]
        finally:
            release.set()
        _, events = await running
        (frame,) = frames(events)
        assert events[-1]["code"] == "RUN_CANCELLED"
        detail = await thread_detail(client, thread)
        assert detail["canContinue"] and "referencedSurfaces" not in detail

    model = ScriptedModel()
    draft = frame["surfaceId"]
    model.enqueue(AIMessage(content=f"[填写](cb://surface/{draft})"))
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        _, events = await run(client, thread, forwardedProps={"continue": True})
        assert finished(events) and not frames(events)
        result = receipt(model, "form")
        assert result.artifact is None and f"cb://surface/{draft}" in result.text
        detail = await thread_detail(client, thread)
        assert detail["referencedSurfaces"] == [
            {"surfaceId": draft, "operations": frame["a2ui_operations"]}
        ]


async def test_surface_ids_are_shared_by_presentations_and_scoped_to_thread(agent):
    client, model, _ = agent
    thread = await create_thread(client)
    draft = await open_editor(client, model, thread)
    model.enqueue(tool_call("show_ui", FORM, "form"))
    _, events = await run(client, thread, "再给一张独立表单")
    (inline,) = frames(events)
    key = inline["surfaceId"]
    assert all(UUID(value).version == 7 for value in (thread, draft, key))
    assert key != draft and inline["presentation"] == "inline"
    assert f"cb://surface/{key}" in receipt(model, "form").text
    assert (await read_canvas(client, thread, draft))["revision"] == 1
    url = canvas_url(thread, key)
    assert (await client.get(url, headers=auth_headers())).status_code == 404
    response = await client.patch(url, headers=auth_headers(), json={"revision": 1, "open": False})
    assert response.status_code == 404
    model.enqueue(tool_call("open_canvas", {**EDITOR, "surface_id": key}, "collision"))
    _, events = await run(client, thread, "使用同名画布")
    assert not frames(events) and receipt(model, "collision").status == "error"
    other = await create_thread(client)
    model.enqueue(AIMessage(content=f"[填写](cb://surface/{key})"))
    await run(client, other, "展示表单")
    assert "referencedSurfaces" not in await thread_detail(client, other)
    model.enqueue(tool_call("open_canvas", {"surface_id": draft}, "separate"))
    _, events = await run(client, other, "打开另一会话的画布")
    assert not frames(events) and receipt(model, "separate").status == "error"


async def test_each_inline_view_is_immutable_and_remains_in_history(agent):
    client, model, stub = agent
    thread = await create_thread(client)
    calls = [
        tool_call(
            "show_ui",
            {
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
    assert "referencedSurfaces" not in detail
    links = [f"[查看](cb://surface/{v['surfaceId']})" for v in views]
    model.enqueue(AIMessage(content="\n\n".join(links)))
    await run(client, thread, "展示之前的结果")
    detail = await thread_detail(client, thread)
    assert {s["surfaceId"]: s["operations"] for s in detail["referencedSurfaces"]} == {
        v["surfaceId"]: v["a2ui_operations"] for v in views
    }
    assert detail["canvases"] == []
    invalid = {"a2uiClientDataModel": {"surfaces": {"card": {"x": 1}}}}
    assert (await run(client, thread, "修改", forwardedProps=invalid))[0].status_code == 400
    assert not stub.calls


async def test_streamed_show_ui_arguments_emit_only_the_validated_snapshot(
    surface_id,
    settings,
):
    draft = surface_id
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
                '{"components":[{"id":"root","component":"Column","children":["a","b"]}',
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

    model = Streaming()
    model.enqueue(AIMessage(content=""), AIMessage(content=f"[推荐](cb://surface/{draft})"))
    app = app_with_model(settings, model, BusinessStub())
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "推荐两件")
        assert finished(events), events
        args = json.loads("".join(e["delta"] for e in events if e["type"] == "TOOL_CALL_ARGS"))
        assert len(args["components"]) == 3
        (final,) = frames(events)
        assert "building" not in final and "第一项" in str(final) and "第二项" in str(final)
        detail = await thread_detail(client, thread)
        (kept,) = detail["referencedSurfaces"]
        assert kept["operations"] == final["a2ui_operations"]
