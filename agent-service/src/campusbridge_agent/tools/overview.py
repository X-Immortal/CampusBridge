import asyncio
from typing import Any

from langchain.tools import ToolRuntime, tool
from pydantic import StrictBool

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, or_else, required
from campusbridge_agent.clients.generated.api.notifications import list_1 as list_notifications
from campusbridge_agent.clients.generated.api.notifications import unread_count
from campusbridge_agent.clients.generated.api.points import account
from campusbridge_agent.clients.generated.api.public_reviews import list_ as public_reviews
from campusbridge_agent.clients.generated.api.reviews import list_reviews
from campusbridge_agent.clients.generated.api.tasks import pending_task_count, task_overview
from campusbridge_agent.clients.generated.api.users import (
    get_my_profile,
    get_user_homepage,
    search_users,
)
from campusbridge_agent.clients.generated.api.verifications import get_my_verification
from campusbridge_agent.schemas import Page, PositiveId, Size
from campusbridge_agent.tools.common import BusinessTool, clipped, paged, project

PUBLIC_PROFILE_FIELDS = (
    "userId",
    "nickname",
    "avatarUrl",
    "campus",
    "verified",
    "followerCount",
    "followingCount",
    "followedByCurrentUser",
    "mutualFollow",
)
PUBLIC_REVIEW_FIELDS = (
    "id",
    "rating",
    "revieweeRole",
    "reviewerNickname",
    "taskTitle",
    "comment",
    "createdAt",
)
REPUTATION_FIELDS = (
    "averageRating",
    "providerReviewCount",
    "providerBreachCount",
    "requesterReviewCount",
    "requesterBreachCount",
    "requesterCompletedCount",
    "requesterPositiveRate",
    "providerCompletedCount",
    "providerPositiveRate",
)


def overview_tools(business: BusinessApi) -> list[BusinessTool]:
    @tool
    async def get_my_account_overview(runtime: ToolRuntime[AgentRuntimeContext]) -> dict[str, Any]:
        """读取本人当前账户、实名状态、信用和积分签到情况。"""
        context = runtime.context
        profile, points, verification = await asyncio.gather(
            business.call(context, get_my_profile.asyncio_detailed(client=business.client)),
            business.call(context, account.asyncio_detailed(client=business.client)),
            business.call(
                context, get_my_verification.asyncio_detailed(client=business.client), optional=True
            ),
        )
        return clipped(
            {
                **project(profile, "nickname", "campus", "verified"),
                **project(points, "balance", "frozenBalance", "checkedInToday"),
                "verification": project(verification, "status", "rejectReason"),
            }
        )

    @tool
    async def get_user_public_profile(
        user_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> dict[str, Any]:
        """读取指定用户的公开资料、合作记录、关注状态和最近五条公开评价。"""
        profile, reviews = await asyncio.gather(
            business.call(
                runtime.context,
                get_user_homepage.asyncio_detailed(client=business.client, user_id=user_id),
            ),
            business.call(
                runtime.context,
                public_reviews.asyncio_detailed(client=business.client, user_id=user_id, size=5),
            ),
        )
        return clipped(
            {
                **project(profile, *PUBLIC_PROFILE_FIELDS),
                "reviewSummary": project(profile.review_summary, *REPUTATION_FIELDS),
                "recentReviews": [
                    project(item, *PUBLIC_REVIEW_FIELDS) for item in or_else(reviews.items, [])[:5]
                ],
            }
        )

    @tool
    async def list_unread_notifications(
        runtime: ToolRuntime[AgentRuntimeContext],
    ) -> dict[str, Any]:
        """查询本人未读通知数量与最近的未读通知。"""
        counts, notifications = await asyncio.gather(
            business.call(runtime.context, unread_count.asyncio_detailed(client=business.client)),
            business.call(
                runtime.context,
                list_notifications.asyncio_detailed(
                    client=business.client, unread_only=True, size=10
                ),
            ),
        )
        return clipped(
            {
                "unreadCount": required(counts.unread_count),
                "notifications": [
                    project(
                        item,
                        "id",
                        "title",
                        "content",
                        "type",
                        "relatedType",
                        "relatedId",
                        "createdAt",
                    )
                    for item in or_else(notifications.items, [])
                ],
            }
        )

    @tool
    async def list_pending_tasks(
        runtime: ToolRuntime[AgentRuntimeContext],
        page: Page = 1,
        size: Size = 5,
        count_only: StrictBool = False,
    ) -> dict[str, Any]:
        """查询本人待办及当前责任，数量与未读通知无关。仅询问数量时使用 count_only。"""
        if count_only:
            return {
                "total": await business.call(
                    runtime.context, pending_task_count.asyncio_detailed(client=business.client)
                )
            }
        result = await business.call(
            runtime.context,
            task_overview.asyncio_detailed(client=business.client, page=page, size=size),
        )
        return paged(
            result,
            lambda row: project(
                row,
                "taskId",
                "title",
                "myRole",
                "taskStatus",
                "nextAction",
                "dueAt",
                "deliveryDeadline",
                "cancellationAt",
                "negotiationId",
                "proofId",
                "candidateCount",
                "peerName",
                "rewardType",
                "rewardAmount",
            ),
            size=size,
        )

    @tool
    async def search_users_by_nickname(
        keyword: str,
        runtime: ToolRuntime[AgentRuntimeContext],
        page: Page = 1,
        size: Size = 5,
    ) -> dict[str, Any]:
        """按昵称搜索用户，查看校区、院系、简介和关注状态。"""
        users = await business.call(
            runtime.context,
            search_users.asyncio_detailed(
                client=business.client, keyword=keyword, page=page, size=size
            ),
        )
        return paged(
            users, lambda user: project(user, *PUBLIC_PROFILE_FIELDS, "bio", "college"), size=size
        )

    @tool
    async def get_task_reviews(
        task_id: PositiveId,
        runtime: ToolRuntime[AgentRuntimeContext],
    ) -> dict[str, Any]:
        """按任务查询双方可见的履约评价。"""
        reviews = await business.call(
            runtime.context, list_reviews.asyncio_detailed(client=business.client, task_id=task_id)
        )
        return {
            "taskId": task_id,
            "items": [
                project(item, *PUBLIC_REVIEW_FIELDS, "reviewerId", "revieweeId", "taskId")
                for item in reviews
            ],
        }

    return [
        BusinessTool(get_my_account_overview),
        BusinessTool(get_user_public_profile),
        BusinessTool(list_unread_notifications),
        BusinessTool(list_pending_tasks),
        BusinessTool(search_users_by_nickname),
        BusinessTool(get_task_reviews),
    ]
