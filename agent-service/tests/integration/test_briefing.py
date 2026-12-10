from scripted import BusinessStub, ScriptedModel, app_with_model, create_thread, http_client, run


async def test_briefing_is_emitted_once_and_remains_silent_without_items(settings):
    stub = BusinessStub()
    stub.checked_in_today = False
    model = ScriptedModel()
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        with_items = await create_thread(client)
        _, opening = await run(client, with_items)
        assert any(
            event["type"] == "ACTIVITY_SNAPSHOT" and "今日尚未签到" in str(event)
            for event in opening
        ), opening
        assert not model.calls
        counts = sum(call[1] == "/notifications/unread-count" for call in stub.calls)
        _, followup = await run(client, with_items, "你好")
        assert not [event for event in followup if event["type"] == "ACTIVITY_SNAPSHOT"]
        assert counts == sum(call[1] == "/notifications/unread-count" for call in stub.calls)
        stub.checked_in_today = True
        empty = await create_thread(client)
        _, quiet = await run(client, empty)
        assert quiet[-1]["outcome"]["type"] == "success"
        assert not [
            event
            for event in quiet
            if event["type"] in {"ACTIVITY_SNAPSHOT", "TEXT_MESSAGE_CONTENT"}
        ]
