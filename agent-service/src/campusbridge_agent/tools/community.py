import asyncio
from enum import StrEnum
from typing import Annotated, Any

from langchain.tools import ToolRuntime, tool
from langchain_core.tools import BaseTool
from langgraph.types import Command
from pydantic import Field, StringConstraints

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError, or_else, required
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
from campusbridge_agent.clients.generated.models.post_view_status import PostViewStatus
from campusbridge_agent.clients.generated.models.reply_view import ReplyView
from campusbridge_agent.clients.generated.types import UNSET, Unset
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.tools.common import (
    Preflight,
    PreparedWrite,
    clipped,
    paged,
    project,
    tool_result,
)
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
            if not args.get("title"):
                raise BusinessApiError(AgentErrorCode.VALIDATION_FAILED, "发帖须填写标题与正文")
            tags = list(dict.fromkeys(args.get("tags") or []))
            locked = {**args, "tags": tags}
            return PreparedWrite(
                "发布社区帖子",
                locked,
                {"title": args["title"], "content": args["content"], "tags": tags},
                "帖子对校园社区公开，标题、正文及标签须遵守禁留站外联系方式规则。",
            )
        if not args.get("post_id") or len(args["content"]) > 2000:
            raise BusinessApiError(
                AgentErrorCode.VALIDATION_FAILED, "回复须指定帖子，正文最多 2000 字"
            )
        result = await call(get_post_detail.asyncio_detailed, context, post_id=args["post_id"])
        post = required(result.post)
        if post.status != PostViewStatus.PUBLISHED:
            raise BusinessApiError(AgentErrorCode.POST_STATE_CONFLICT, "只有开放帖子接受回复")
        return PreparedWrite(
            "回复社区帖子",
            args,
            {
                "postId": required(post.id),
                "title": required(post.title),
                "content": args["content"],
                "parentReplyId": args.get("parent_reply_id"),
            },
            "回复会公开展示，正文须遵守禁留站外联系方式规则。",
        )

    @tool
    async def search_community_posts(
        mode: PostReadMode,
        runtime: ToolRuntime[AgentRuntimeContext],
        keyword: str | None = None,
        tag: Tag | None = None,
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
        content: PostText,
        runtime: ToolRuntime[AgentRuntimeContext],
        title: Title | None = None,
        tags: Tags | None = None,
        post_id: PositiveId | None = None,
        parent_reply_id: PositiveId | None = None,
    ) -> Command:
        """审批后发布校园社区帖子或回复，支持两级楼中楼。"""
        locked = runtime.state["pending_approval"]["locked_params"]
        if mode == PostWriteMode.POST:
            result = await call(
                create_post_with_images.asyncio_detailed,
                runtime.context,
                body=CreatePostRequest(title=locked["title"], content=content, tags=locked["tags"]),
            )
            data = project(result, "id", "title", "status", "tags")
        else:
            result = await call(
                create_reply.asyncio_detailed,
                runtime.context,
                post_id=locked["post_id"],
                body=CreateReplyRequest(content=content, parent_reply_id=parent_reply_id or UNSET),
            )
            data = project(result, "id", "postId", "parentReplyId", "rootReplyId", "status")
        return tool_result(runtime, data)

    return [search_community_posts, publish_community_post], {
        "publish_community_post": prepare_community_write
    }
