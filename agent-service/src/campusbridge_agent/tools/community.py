import asyncio
from enum import StrEnum
from typing import Annotated

from langchain.tools import tool
from langgraph.types import Command
from pydantic import AfterValidator, Field, StringConstraints

from campusbridge_agent.clients.business_api import BusinessApi, or_else, required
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
from campusbridge_agent.clients.generated.models.post_view import PostView
from campusbridge_agent.clients.generated.models.reply_view import ReplyView
from campusbridge_agent.clients.generated.types import UNSET, Unset
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import Page, PositiveId, Size
from campusbridge_agent.tools.common import (
    BusinessTool,
    PreparedWrite,
    ToolData,
    invalid,
    json_fields,
    paged,
    tool_result,
)
from campusbridge_agent.tools.state import (
    BusinessRuntime,
    ToolState,
)

TopicTag = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=20)]

TopicTags = Annotated[
    list[TopicTag], Field(max_length=5), AfterValidator(lambda values: list(dict.fromkeys(values)))
]


def post_summary(post: PostView) -> ToolData:
    return json_fields(
        id=post.id,
        title=post.title,
        content=post.content,
        tags=post.tags,
        status=post.status,
        author_name=post.author_name,
        author_id=post.author_id,
        reply_count=post.reply_count,
        like_count=post.like_count,
        pinned_reply_id=post.pinned_reply_id,
        created_at=post.created_at,
    )


def reply_summary(reply: ReplyView) -> ToolData:
    return json_fields(
        id=reply.id,
        post_id=reply.post_id,
        root_reply_id=reply.root_reply_id,
        parent_reply_id=reply.parent_reply_id,
        content=reply.content,
        author_name=reply.author_name,
        parent_author_name=reply.parent_author_name,
        author_id=reply.author_id,
        created_at=reply.created_at,
        child_count=reply.child_count,
        like_count=reply.like_count,
    )


class PostReadMode(StrEnum):
    SEARCH = "search"
    DETAIL = "detail"
    REPLY_CHILDREN = "reply_children"


class PostWriteMode(StrEnum):
    POST = "post"
    REPLY = "reply"


def reply_view(reply: ReplyView) -> ToolData:
    return {
        **reply_summary(reply),
        "childPreview": [reply_summary(item) for item in or_else(reply.child_preview, [])[:3]],
    }


def community_tools(business: BusinessApi) -> list[BusinessTool]:
    call = business.call

    async def prepare_community_write(
        context: AgentRuntimeContext,
        state: ToolState,
        *,
        mode: PostWriteMode,
        content: str,
        title: str | None,
        tags: list[str] | None,
        post_id: int | None,
        parent_reply_id: int | None,
    ) -> PreparedWrite:
        if mode == PostWriteMode.POST:
            if not title:
                raise invalid("请填写帖子标题")
            if post_id or parent_reply_id:
                raise invalid("请明确要发新帖还是回复已有帖子")
            return PreparedWrite(
                "发布社区帖子",
                json_fields(mode=mode, title=title, content=content, tags=tags or []),
                "提交后按内容检查结果公开或送审。",
            )
        if tags or title or len(content) > 2000:
            raise invalid("回复只填写正文，最多 2000 字")
        if not post_id:
            raise invalid("请指定帖子编号")
        locked = json_fields(mode=mode, content=content, post_id=post_id)
        if parent_reply_id:
            locked["parentReplyId"] = parent_reply_id
        return PreparedWrite("回复社区帖子", locked, "回复将公开展示。")

    @tool
    async def search_community_posts(
        mode: PostReadMode,
        runtime: BusinessRuntime,
        keyword: str | None = None,
        tag: str | None = None,
        post_id: PositiveId | None = None,
        root_reply_id: PositiveId | None = None,
        page: Page = 1,
        size: Size = 5,
    ) -> Command[str]:
        """按关键词或标签查帖子，读取详情、置顶回复与楼中楼。"""
        context = runtime.context
        if mode == PostReadMode.SEARCH:
            result = await call(
                context,
                list_posts.asyncio_detailed(
                    client=business.client,
                    keyword=keyword or UNSET,
                    tag=tag or UNSET,
                    status=ListPostsStatus.PUBLISHED,
                    page=page,
                    size=size,
                ),
            )
            return tool_result(runtime, paged(result, post_summary, size=size))
        if post_id is None:
            raise invalid("请指定帖子编号")
        if mode == PostReadMode.REPLY_CHILDREN:
            if root_reply_id is None:
                raise invalid("请指定一级回复编号")
            result = await call(
                context,
                list_children.asyncio_detailed(
                    client=business.client,
                    post_id=post_id,
                    root_reply_id=root_reply_id,
                    page=page,
                    size=size,
                ),
            )
            return tool_result(runtime, paged(result, reply_view, size=size))
        detail, replies = await asyncio.gather(
            call(
                context, get_post_detail.asyncio_detailed(client=business.client, post_id=post_id)
            ),
            call(
                context,
                list_replies.asyncio_detailed(
                    client=business.client, post_id=post_id, size=size, page=page
                ),
            ),
        )
        return tool_result(
            runtime,
            {
                "post": post_summary(required(detail.post)),
                "pinnedReply": reply_view(detail.pinned_reply)
                if not isinstance(detail.pinned_reply, Unset)
                else None,
                "replies": paged(replies, reply_view, size=size),
            },
        )

    @tool
    async def publish_community_post(
        mode: PostWriteMode,
        content: Annotated[str, Field(min_length=1, max_length=5000, pattern=r"\S")],
        runtime: BusinessRuntime,
        title: Annotated[str, Field(min_length=1, max_length=100, pattern=r"\S")] | None = None,
        tags: TopicTags | None = None,
        post_id: PositiveId | None = None,
        parent_reply_id: PositiveId | None = None,
    ) -> Command[str]:
        """审批后发布校园社区帖子或回复，支持两级楼中楼。"""
        if mode == PostWriteMode.POST:
            assert title is not None
            result = await call(
                runtime.context,
                create_post_with_images.asyncio_detailed(
                    client=business.client,
                    body=CreatePostRequest(
                        title=title,
                        content=content,
                        tags=tags or [],
                    ),
                ),
            )
            data = json_fields(
                id=result.id,
                title=result.title,
                status=result.status,
                tags=result.tags,
            )
        else:
            assert post_id is not None
            result = await call(
                runtime.context,
                create_reply.asyncio_detailed(
                    client=business.client,
                    post_id=post_id,
                    body=CreateReplyRequest(
                        content=content, parent_reply_id=parent_reply_id or UNSET
                    ),
                ),
            )
            data = json_fields(
                id=result.id,
                post_id=result.post_id,
                parent_reply_id=result.parent_reply_id,
                root_reply_id=result.root_reply_id,
                status=result.status,
            )
        return tool_result(runtime, data)

    return [
        BusinessTool(search_community_posts),
        BusinessTool(publish_community_post, prepare_community_write),
    ]
