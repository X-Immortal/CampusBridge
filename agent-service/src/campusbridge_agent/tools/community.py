import asyncio
from enum import StrEnum
from typing import Any

from langchain.tools import ToolRuntime, tool
from langchain_core.tools import BaseTool
from langgraph.types import Command

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError, or_else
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
from campusbridge_agent.clients.generated.models.reply_view import ReplyView
from campusbridge_agent.clients.generated.types import UNSET, Unset
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.schemas import Page, PositiveId, Size
from campusbridge_agent.tools.common import (
    Preflight,
    PreparedWrite,
    clipped,
    paged,
    project,
    tool_result,
)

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


class PostReadMode(StrEnum):
    SEARCH = "search"
    DETAIL = "detail"
    REPLY_CHILDREN = "reply_children"


class PostWriteMode(StrEnum):
    POST = "post"
    REPLY = "reply"


def reply_view(reply: ReplyView) -> dict[str, Any]:
    return {
        **project(reply, *REPLY_FIELDS),
        "childPreview": [
            project(item, *REPLY_FIELDS) for item in or_else(reply.child_preview, [])[:3]
        ],
    }


def community_tools(business: BusinessApi) -> tuple[list[BaseTool], dict[str, Preflight]]:
    call = business.call

    async def prepare_community_write(
        context: AgentRuntimeContext, state: dict[str, Any], args: dict[str, Any]
    ) -> PreparedWrite:
        if args["mode"] == PostWriteMode.POST:
            return PreparedWrite.from_args("发布社区帖子", args, "帖子将公开展示。")
        if not args.get("post_id"):
            raise BusinessApiError(AgentErrorCode.VALIDATION_FAILED, "请指定帖子编号")
        return PreparedWrite.from_args("回复社区帖子", args, "回复将公开展示。")

    @tool
    async def search_community_posts(
        mode: PostReadMode,
        runtime: ToolRuntime[AgentRuntimeContext],
        keyword: str | None = None,
        tag: str | None = None,
        post_id: PositiveId | None = None,
        root_reply_id: PositiveId | None = None,
        page: Page = 1,
        size: Size = 10,
    ) -> dict[str, Any]:
        """按关键词或标签查帖子，读取详情、置顶回复与楼中楼。"""
        context = runtime.context
        if mode == PostReadMode.SEARCH:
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
            raise BusinessApiError(AgentErrorCode.VALIDATION_FAILED, "请指定帖子编号")
        if mode == PostReadMode.REPLY_CHILDREN:
            if root_reply_id is None:
                raise BusinessApiError(AgentErrorCode.VALIDATION_FAILED, "请指定一级回复编号")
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
                "post": project(detail.post, *POST_FIELDS),
                "pinnedReply": reply_view(detail.pinned_reply)
                if not isinstance(detail.pinned_reply, Unset)
                else None,
                "replies": paged(replies, reply_view, size=size),
            }
        )

    @tool
    async def publish_community_post(
        mode: PostWriteMode,
        content: str,
        runtime: ToolRuntime[AgentRuntimeContext],
        title: str | None = None,
        tags: list[str] | None = None,
        post_id: PositiveId | None = None,
        parent_reply_id: PositiveId | None = None,
    ) -> Command:
        """审批后发布校园社区帖子或回复，支持两级楼中楼。"""
        if mode == PostWriteMode.POST:
            result = await call(
                create_post_with_images.asyncio_detailed,
                runtime.context,
                body=CreatePostRequest(title=title or "", content=content, tags=tags or []),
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
