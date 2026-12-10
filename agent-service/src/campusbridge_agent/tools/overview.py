import asyncio
from datetime import UTC, datetime, timedelta

from langchain.tools import ToolRuntime, tool

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError
from campusbridge_agent.clients.generated.api.notifications import list_1 as list_notifications
from campusbridge_agent.clients.generated.api.notifications import unread_count
from campusbridge_agent.clients.generated.api.points import account, check_in
from campusbridge_agent.clients.generated.api.public_reviews import list_ as public_reviews
from campusbridge_agent.clients.generated.api.public_reviews import summary
from campusbridge_agent.clients.generated.api.task_applications import list_my_applications
from campusbridge_agent.clients.generated.api.tasks import list_my_fulfillments, list_my_tasks
from campusbridge_agent.clients.generated.api.users import get_user_homepage
from campusbridge_agent.clients.generated.models.list_my_fulfillments_role import (
    ListMyFulfillmentsRole,
)
from campusbridge_agent.clients.generated.models.list_my_fulfillments_status import (
    ListMyFulfillmentsStatus,
)
from campusbridge_agent.clients.generated.models.list_my_tasks_role import ListMyTasksRole
from campusbridge_agent.clients.generated.models.list_my_tasks_status import ListMyTasksStatus
from campusbridge_agent.memory.draft_sync import parse_timestamp
from campusbridge_agent.tools.common import clipped, project
from campusbridge_agent.tools.tasks import CARD_FIELDS, PositiveId

PUBLIC_PROFILE_FIELDS = (
    "userId",
    "nickname",
    "avatarUrl",
    "campus",
    "verified",
    "creditLevel",
    "creditScore",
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
    "requesterCompletedCount",
    "requesterPositiveRate",
    "providerCompletedCount",
    "providerPositiveRate",
)


async def candidate_profile(
    business: BusinessApi, context: AgentRuntimeContext, user_id: int
) -> dict:
    profile, reputation = await asyncio.gather(
        business.call(get_user_homepage.asyncio_detailed, context, user_id=user_id),
        business.call(summary.asyncio_detailed, context, user_id=user_id),
    )
    return {
        **project(profile, *PUBLIC_PROFILE_FIELDS),
        "reviewSummary": project(reputation, *REPUTATION_FIELDS),
    }


class Briefing:
    def __init__(self, business: BusinessApi):
        self.business = business

    async def read(self, context: AgentRuntimeContext) -> dict:
        call = self.business.call
        (
            counts,
            notifications,
            open_tasks,
            applications,
            points,
            confirmations,
        ) = await asyncio.gather(
            call(unread_count.asyncio_detailed, context),
            call(list_notifications.asyncio_detailed, context, unread_only=True, size=10),
            call(
                list_my_tasks.asyncio_detailed,
                context,
                role=ListMyTasksRole.REQUESTER,
                status=ListMyTasksStatus.OPEN,
                size=10,
            ),
            call(list_my_applications.asyncio_detailed, context),
            call(account.asyncio_detailed, context),
            call(
                list_my_fulfillments.asyncio_detailed,
                context,
                role=ListMyFulfillmentsRole.REQUESTER,
                status=ListMyFulfillmentsStatus.PENDING_CONFIRMATION,
                size=10,
            ),
        )
        now = datetime.now(UTC)
        pending_applications = [
            {
                "taskId": item["application"]["taskId"],
                "applicationId": item["application"]["id"],
                "title": item.get("task", {}).get("title"),
            }
            for item in applications
            if item.get("application", {}).get("status") == "PENDING"
        ]
        # 招募任务下有哪些待选人申请，以发布者可见的列表为准。
        from campusbridge_agent.clients.generated.api.task_applications import list_applications

        recruiting = open_tasks.get("items", [])[:10]
        for item in recruiting:
            if item.get("matchingMode") == "APPLICATION" and item.get("status") == "OPEN":
                candidates = await call(
                    list_applications.asyncio_detailed, context, task_id=item["id"]
                )
                pending_applications.extend(
                    {
                        "taskId": item["id"],
                        "applicationId": candidate["applicationId"],
                        "title": item.get("title"),
                    }
                    for candidate in candidates
                    if candidate.get("status") == "PENDING"
                )

        return clipped(
            {
                "unreadCount": counts.get("unreadCount", 0),
                "notifications": [
                    project(item, "id", "title", "type", "createdAt")
                    for item in notifications.get("items", [])
                ],
                "pendingApplications": pending_applications,
                "pendingConfirmations": [
                    {
                        "fulfillmentId": item["fulfillment"]["id"],
                        "task": project(item.get("task"), "id", "title"),
                    }
                    for item in confirmations.get("items", [])
                    if item.get("fulfillment")
                ],
                "checkedInToday": points.get("checkedInToday", True),
                "expiringTasks": [
                    project(item, *CARD_FIELDS)
                    for item in recruiting
                    if item.get("deadline")
                    and now < parse_timestamp(item["deadline"]) <= now + timedelta(hours=24)
                ],
            }
        )


def overview_tools(business: BusinessApi, briefing: Briefing):
    @tool
    async def get_user_public_profile(
        user_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ):
        """读取指定用户的公开信用、资料、关注状态和最近五条公开评价。"""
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
                    project(item, *PUBLIC_REVIEW_FIELDS) for item in reviews["items"][:5]
                ],
            }
        )

    @tool
    async def get_my_pending_briefing(runtime: ToolRuntime[AgentRuntimeContext]):
        """汇总未读通知、待处理申请、待确认履约、将截止的招募及当日签到。"""
        return await briefing.read(runtime.context)

    @tool
    async def daily_check_in(runtime: ToolRuntime[AgentRuntimeContext]):
        """执行北京时间今日签到，成功增加 5 积分，重复签到返回当日已签到。"""
        try:
            result = await business.call(check_in.asyncio_detailed, runtime.context)
        except BusinessApiError as exc:
            if exc.error_code != "ALREADY_CHECKED_IN_TODAY":
                raise
            return {"code": exc.error_code, "checkedInToday": True}
        return {"checkedInToday": True, **project(result, "balance", "points", "reward")}

    return [get_user_public_profile, get_my_pending_briefing, daily_check_in]
