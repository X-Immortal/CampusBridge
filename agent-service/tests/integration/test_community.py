from core_data import CREATED_AT
from scripted import (
    approval,
    create_thread,
    finished,
    run,
    success,
    tool_call,
    tool_results,
)
from support import business_id


def post_view(**fields):
    return {
        "id": business_id(73),
        "title": "图书馆开门时间",
        "content": "正文" * 500,
        "status": "PUBLISHED",
        "tags": ["图书馆"],
        "authorId": business_id(202),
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
        "postId": business_id(73),
        "content": content,
        "authorId": business_id(101),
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


async def test_community_detail_retains_pinned_reply_and_approved_nested_reply(agent):
    client, model, stub = agent
    post = post_view(
        pinnedReplyId=business_id(11),
        replyCount=2,
        imageCount=1,
        authorAvatarUrl=f"/api/v1/users/{business_id(202)}/avatar",
    )
    child = reply_view(
        business_id(12), "周末也开", rootReplyId=business_id(11), parentReplyId=business_id(11)
    )
    root = reply_view(business_id(11), "图书馆九点开门", childCount=1, childPreview=[child])
    stub.routes[("GET", f"/posts/{business_id(73)}")] = {
        "post": post,
        "pinnedReply": root,
        "pinnedReplyId": business_id(11),
        "images": [
            {
                "id": business_id(7),
                "fileName": "cat.png",
                "size": 42,
                "contentType": "image/png",
                "fileUrl": f"/api/v1/posts/{business_id(73)}/images/{business_id(7)}",
            }
        ],
        "likedByCurrentUser": False,
        "markedByCurrentUser": False,
    }
    stub.routes[("GET", f"/posts/{business_id(73)}/replies")] = {
        "items": [root],
        "total": 1,
        "page": 1,
        "size": 20,
    }
    stub.routes[("GET", f"/posts/{business_id(73)}/replies/{business_id(11)}/children")] = {
        "items": [child],
        "total": 1,
        "page": 1,
        "size": 20,
    }
    stub.routes[("POST", f"/posts/{business_id(73)}/replies")] = success(
        reply_view(
            business_id(13), "多谢提醒", rootReplyId=business_id(11), parentReplyId=business_id(12)
        ),
        status=201,
    )
    model.enqueue(
        tool_call("get_post_detail", {"postId": business_id(73)}, "detail"),
        tool_call("list_post_replies", {"postId": business_id(73)}, "replies"),
        tool_call(
            "list_reply_children",
            {"postId": business_id(73), "rootReplyId": business_id(11)},
            "children",
        ),
        tool_call(
            "reply_to_post",
            {
                "postId": business_id(73),
                "parentReplyId": business_id(12),
                "content": "多谢提醒",
            },
            "reply",
        ),
    )
    thread = await create_thread(client)
    _, events = await run(client, thread, "查看置顶答复后回复楼中楼")
    detail, replies, children = tool_results(events)
    assert detail["pinnedReply"] == replies["items"][0]
    assert detail["pinnedReply"]["childPreview"] == children["items"]
    assert children["items"][0]["content"] == child["content"]
    assert detail["post"]["uri"] == f"cb://post/{business_id(73)}"
    assert detail["post"]["avatarUri"] == f"cb://user/{business_id(202)}/avatar"
    assert (
        detail["pinnedReply"]["childPreview"][0]["uri"]
        == f"cb://reply/{business_id(73)}/{business_id(12)}"
    )
    assert detail["images"] == [
        {"id": business_id(7), "uri": f"cb://post/{business_id(73)}/image/{business_id(7)}"}
    ]
    assert detail["post"]["content"] == post["content"]
    assert [c[1] for c in stub.calls] == [
        f"/posts/{business_id(73)}",
        f"/posts/{business_id(73)}/replies",
        f"/posts/{business_id(73)}/replies/{business_id(11)}/children",
        f"/posts/{business_id(73)}",
    ]
    target = events[-1]["outcome"]["interrupts"][0]["metadata"]["target"]
    assert target == {
        "type": "reply",
        "postId": business_id(73),
        "replyId": business_id(12),
        "label": f"{post['title']} · 回复",
    }
    _, final = await run(client, thread, resume=approval(events))
    assert finished(final)
    (reply,) = tool_results(final)
    assert reply["rootReplyId"] == business_id(11)
    assert reply["uri"] == f"cb://reply/{business_id(73)}/{business_id(13)}"
    writes = [call[:3] for call in stub.calls if call[0] == "POST"]
    assert writes == [
        (
            "POST",
            f"/posts/{business_id(73)}/replies",
            {"content": "多谢提醒", "parentReplyId": business_id(12)},
        )
    ]


async def test_post_approval_preserves_arguments_including_duplicate_tags(agent):
    client, model, stub = agent
    stub.routes["POST", "/posts"] = success(
        post_view(id=business_id(74), title="咨询校车", content="周末是否开行", tags=[]), status=201
    )
    thread = await create_thread(client)
    tag = "🎓" * 20
    args = {"title": "咨询校车", "content": "周末是否开行"}
    for index, tags in enumerate([[tag + "甲"], [""], ["甲"] * 6]):
        model.enqueue(tool_call("publish_community_post", {**args, "tags": tags}, f"bad{index}"))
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
    (published,) = tool_results(posted)
    assert published["status"] == "PUBLISHED"
    assert stub.calls[0][:3] == (
        "POST",
        "/posts",
        {"title": "咨询校车", "content": "周末是否开行", "tags": [tag, tag, "校车"]},
    )
