import json

from core_data import CREATED_AT
from scripted import (
    BusinessStub,
    ScriptedModel,
    app_with_model,
    approval,
    create_thread,
    finished,
    http_client,
    run,
    success,
    tool_call,
)


def post_view(**fields):
    return {
        "id": 73,
        "title": "图书馆开门时间",
        "content": "正文" * 500,
        "status": "PUBLISHED",
        "tags": ["图书馆"],
        "authorId": 202,
        "authorAvatarUrl": None,
        "authorName": "小桥",
        "pinnedReplyId": None,
        "createdAt": CREATED_AT,
        "updatedAt": CREATED_AT,
        "imageCount": 0,
        "likeCount": 0,
        "markCount": 0,
        "replyCount": 0,
        "coverUrl": None,
        "viewerLiked": False,
        "viewerMarked": False,
        **fields,
    }


def reply_view(reply_id, content, **fields):
    return {
        "id": reply_id,
        "postId": 73,
        "content": content,
        "authorId": 101,
        "authorAvatarUrl": None,
        "authorName": "小陈",
        "createdAt": CREATED_AT,
        "likeCount": 0,
        "likedByCurrentUser": False,
        "status": "PUBLISHED",
        "rootReplyId": None,
        "parentReplyId": None,
        "parentAuthorName": None,
        "childCount": 0,
        "childPreview": [],
        **fields,
    }


async def test_community_detail_retains_pinned_reply_and_approved_nested_reply(settings):
    stub = BusinessStub()
    post = post_view(
        pinnedReplyId=11, replyCount=2, imageCount=1, authorAvatarUrl="/api/v1/users/202/avatar"
    )
    child = reply_view(12, "周末也开", rootReplyId=11, parentReplyId=11)
    root = reply_view(11, "图书馆九点开门", childCount=1, childPreview=[child])
    stub.routes[("GET", "/posts/73")] = {
        "post": post,
        "pinnedReply": root,
        "pinnedReplyId": 11,
        "images": [
            {
                "id": 7,
                "fileName": "cat.png",
                "size": 42,
                "contentType": "image/png",
                "fileUrl": "/api/v1/posts/73/images/7",
            }
        ],
        "likedByCurrentUser": False,
        "markedByCurrentUser": False,
    }
    stub.routes[("GET", "/posts/73/replies")] = {"items": [root], "total": 1, "page": 1, "size": 20}
    stub.routes[("GET", "/posts/73/replies/11/children")] = {
        "items": [child],
        "total": 1,
        "page": 1,
        "size": 20,
    }
    stub.routes[("POST", "/posts/73/replies")] = success(
        reply_view(13, "多谢提醒", rootReplyId=11, parentReplyId=12), status=201
    )
    model = ScriptedModel()
    model.enqueue(
        tool_call("get_post_detail", {"postId": 73}, "detail"),
        tool_call("list_post_replies", {"postId": 73}, "replies"),
        tool_call(
            "list_reply_children",
            {"postId": 73, "rootReplyId": 11},
            "children",
        ),
        tool_call(
            "reply_to_post",
            {
                "postId": 73,
                "parentReplyId": 12,
                "content": "多谢提醒",
            },
            "reply",
        ),
    )
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        _, events = await run(client, thread, "查看置顶答复后回复楼中楼")
        assert "pinnedReply" in str(events) and "周末也开" in str(events)
        detail = next(
            json.loads(e["content"])
            for e in events
            if e["type"] == "TOOL_CALL_RESULT" and e["toolCallId"] == "detail"
        )
        assert detail["post"]["uri"] == "cb://post/73"
        assert detail["post"]["avatarUri"] == "cb://user/202/avatar"
        assert detail["pinnedReply"]["childPreview"][0]["uri"] == "cb://reply/73/12"
        assert detail["images"] == [{"id": 7, "uri": "cb://post/73/image/7"}]
        assert post["content"] in str(events)
        assert [c[1] for c in stub.calls] == [
            "/posts/73",
            "/posts/73/replies",
            "/posts/73/replies/11/children",
            "/posts/73",
        ]
        target = events[-1]["outcome"]["interrupts"][0]["metadata"]["target"]
        assert target == {
            "type": "reply",
            "postId": 73,
            "replyId": 12,
            "label": f"{post['title']} · 回复 #12",
        }
        _, final = await run(client, thread, resume=approval(events))
        assert finished(final)
        assert any(
            event["type"] == "TOOL_CALL_RESULT" and "rootReplyId" in event["content"]
            for event in final
        )
        writes = [call[:3] for call in stub.calls if call[0] == "POST"]
        assert writes == [
            ("POST", "/posts/73/replies", {"content": "多谢提醒", "parentReplyId": 12})
        ]


async def test_post_approval_preserves_arguments_including_duplicate_tags(settings):
    stub = BusinessStub()
    stub.routes["POST", "/posts"] = success(
        post_view(id=74, title="咨询校车", content="周末是否开行", tags=[]), status=201
    )
    model = ScriptedModel()
    app = app_with_model(settings, model, stub)
    async with app.router.lifespan_context(app), http_client(app) as client:
        thread = await create_thread(client)
        tag = "🎓" * 20
        args = {"title": "咨询校车", "content": "周末是否开行"}
        for index, tags in enumerate([[tag + "甲"], [""], ["甲"] * 6]):
            model.enqueue(
                tool_call("publish_community_post", {**args, "tags": tags}, f"bad{index}")
            )
            _, events = await run(client, thread, "发帖")
            assert "VALIDATION_FAILED" in str(events)
        model.enqueue(tool_call("publish_community_post", {**args, "tags": [tag, tag, "校车"]}))
        _, events = await run(client, thread, "确认这条帖子")
        assert not stub.calls
        assert events[-1]["outcome"]["interrupts"][0]["metadata"]["summary"]["tags"] == [
            tag,
            tag,
            "校车",
        ]
        _, posted = await run(client, thread, resume=approval(events))
        assert any(e["type"] == "TOOL_CALL_RESULT" and "PUBLISHED" in e["content"] for e in posted)
        assert stub.calls[0][:3] == (
            "POST",
            "/posts",
            {"title": "咨询校车", "content": "周末是否开行", "tags": [tag, tag, "校车"]},
        )
