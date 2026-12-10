import asyncio
from typing import Annotated, Literal

from langchain.tools import ToolRuntime, tool
from pydantic import Field, StringConstraints

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError
from campusbridge_agent.clients.generated.api.community import (
    create_post_with_images,
    create_reply,
    get_post_detail,
    list_children,
    list_posts,
    list_replies,
)
from campusbridge_agent.clients.generated.models.create_post_request import CreatePostRequest
from campusbridge_agent.clients.generated.models.create_reply_request import CreateReplyRequest
from campusbridge_agent.clients.generated.models.list_posts_status import ListPostsStatus
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.tools.common import PreparedWrite, clipped, paged, project, tool_result
from campusbridge_agent.tools.tasks import Page, PositiveId, Size

Title = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=100)]
PostText = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=5_000)]
Tag = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=20)]
Tags = Annotated[list[Tag], Field(max_length=5)]

POST_FIELDS = (
    "id",
    "title",
    "content",
    "tags",
    "status",
    "authorName",
    "authorId",
    "replyCount",
    "likeCount",
    "pinnedReplyId",
    "createdAt",
)
REPLY_FIELDS = (
    "id",
    "postId",
    "rootReplyId",
    "parentReplyId",
    "content",
    "authorName",
    "parentAuthorName",
    "authorId",
    "createdAt",
    "childCount",
    "likeCount",
)


def reply_view(reply: dict) -> dict:
    return {
        **project(reply, *REPLY_FIELDS),
        "childPreview": [
            project(item, *REPLY_FIELDS) for item in reply.get("childPreview", [])[:3]
        ],
    }


def community_tools(business: BusinessApi):
    call = business.call

    async def prepare_community_write(context, state, args):
        if args["mode"] == "post":
            if not args.get("title"):
                raise BusinessApiError(400, "VALIDATION_FAILED", "发帖须填写标题与正文")
            tags = list(dict.fromkeys(args.get("tags") or []))
            locked = {**args, "tags": tags}
            return PreparedWrite(
                "发布社区帖子",
                locked,
                {"title": args["title"], "content": args["content"], "tags": tags},
                "帖子对校园社区公开，标题、正文及标签须遵守禁留站外联系方式规则。",
            )
        if not args.get("post_id") or len(args["content"]) > 2000:
            raise BusinessApiError(400, "VALIDATION_FAILED", "回复须指定帖子，正文最多 2000 字")
        result = await call(get_post_detail.asyncio_detailed, context, post_id=args["post_id"])
        post = result["post"]
        if post["status"] != "PUBLISHED":
            raise BusinessApiError(409, "POST_STATE_CONFLICT", "只有开放帖子接受回复")
        return PreparedWrite(
            "回复社区帖子",
            args,
            {
                "postId": post["id"],
                "title": post["title"],
                "content": args["content"],
                "parentReplyId": args.get("parent_reply_id"),
            },
            "回复会公开展示，正文须遵守禁留站外联系方式规则。",
        )

    @tool
    async def search_community_posts(
        mode: Literal["search", "detail", "reply_children"],
        runtime: ToolRuntime[AgentRuntimeContext],
        keyword: str | None = None,
        tag: Tag | None = None,
        post_id: PositiveId | None = None,
        root_reply_id: PositiveId | None = None,
        page: Page = 1,
        size: Size = 10,
    ):
        """按关键词或标签查帖子，读取详情、置顶回复与楼中楼。"""
        context = runtime.context
        if mode == "search":
            result = await call(
                list_posts.asyncio_detailed,
                context,
                keyword=keyword or UNSET,
                tag=tag or UNSET,
                status=ListPostsStatus.PUBLISHED,
                page=page,
                size=size,
            )
            return paged(result, lambda item: project(item, *POST_FIELDS), size=size)
        if post_id is None:
            raise BusinessApiError(400, "VALIDATION_FAILED", "请指定帖子编号")
        if mode == "reply_children":
            if root_reply_id is None:
                raise BusinessApiError(400, "VALIDATION_FAILED", "请指定一级回复编号")
            result = await call(
                list_children.asyncio_detailed,
                context,
                post_id=post_id,
                root_reply_id=root_reply_id,
                page=page,
                size=size,
            )
            return paged(result, reply_view, size=size)
        detail, replies = await asyncio.gather(
            call(get_post_detail.asyncio_detailed, context, post_id=post_id),
            call(list_replies.asyncio_detailed, context, post_id=post_id, size=size, page=page),
        )
        return clipped(
            {
                "post": project(detail["post"], *POST_FIELDS),
                "pinnedReply": reply_view(detail["pinnedReply"])
                if detail.get("pinnedReply")
                else None,
                "replies": paged(replies, reply_view, size=size),
            }
        )

    @tool
    async def publish_community_post(
        mode: Literal["post", "reply"],
        content: PostText,
        runtime: ToolRuntime[AgentRuntimeContext],
        title: Title | None = None,
        tags: Tags | None = None,
        post_id: PositiveId | None = None,
        parent_reply_id: PositiveId | None = None,
    ):
        """审批后发布校园社区帖子或回复，支持两级楼中楼。"""
        locked = runtime.state["pending_approval"]["locked_params"]
        if mode == "post":
            result = await call(
                create_post_with_images.asyncio_detailed,
                runtime.context,
                body=CreatePostRequest(title=title, content=content, tags=locked["tags"]),
            )
            data = project(result, "id", "title", "status", "tags")
        else:
            result = await call(
                create_reply.asyncio_detailed,
                runtime.context,
                post_id=post_id,
                body=CreateReplyRequest(content=content, parent_reply_id=parent_reply_id or UNSET),
            )
            data = project(result, "id", "postId", "parentReplyId", "rootReplyId", "status")
        return tool_result(runtime, data)

    return [search_community_posts, publish_community_post], {
        "publish_community_post": prepare_community_write
    }
