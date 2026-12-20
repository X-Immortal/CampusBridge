import asyncio
from typing import Any

from langchain.tools import ToolRuntime, tool
from langchain_core.tools import BaseTool

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, or_else, required
from campusbridge_agent.clients.generated.api.notifications import list_1 as list_notifications
from campusbridge_agent.clients.generated.api.notifications import unread_count
from campusbridge_agent.clients.generated.api.public_reviews import list_ as public_reviews
from campusbridge_agent.clients.generated.api.public_reviews import summary
from campusbridge_agent.clients.generated.api.users import get_user_homepage
from campusbridge_agent.schemas import PositiveId
from campusbridge_agent.tools.common import clipped, project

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


async def candidate_profile(
    business: BusinessApi, context: AgentRuntimeContext, user_id: int
) -> dict[str, Any]:
    profile, reputation = await asyncio.gather(
        business.call(get_user_homepage.asyncio_detailed, context, user_id=user_id),
        business.call(summary.asyncio_detailed, context, user_id=user_id),
    )
    return {
        **project(profile, *PUBLIC_PROFILE_FIELDS),
        "reviewSummary": project(reputation, *REPUTATION_FIELDS),
    }


def overview_tools(business: BusinessApi) -> list[BaseTool]:
    @tool
    async def get_user_public_profile(
        user_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> dict[str, Any]:
        """读取指定用户的公开资料、合作记录、关注状态和最近五条公开评价。"""
        profile, reviews = await asyncio.gather(
            candidate_profile(business, runtime.context, user_id),
            business.call(
                public_reviews.asyncio_detailed, runtime.context, user_id=user_id, size=5
            ),
        )
        return clipped(
            {
                **profile,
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
            business.call(unread_count.asyncio_detailed, runtime.context),
            business.call(
                list_notifications.asyncio_detailed, runtime.context, unread_only=True, size=10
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

    return [get_user_public_profile, list_unread_notifications]
