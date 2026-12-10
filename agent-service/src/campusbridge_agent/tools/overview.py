import asyncio
from datetime import UTC, datetime, timedelta
from typing import Any

from langchain.tools import ToolRuntime, tool
from langchain_core.tools import BaseTool

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError, or_else, required
from campusbridge_agent.clients.generated.api.notifications import list_1 as list_notifications
from campusbridge_agent.clients.generated.api.notifications import unread_count
from campusbridge_agent.clients.generated.api.points import account, check_in
from campusbridge_agent.clients.generated.api.public_reviews import list_ as public_reviews
from campusbridge_agent.clients.generated.api.public_reviews import summary
from campusbridge_agent.clients.generated.api.task_applications import (
    list_applications,
    list_my_applications,
)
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
from campusbridge_agent.clients.generated.models.task_application_view_status import (
    TaskApplicationViewStatus as ApplicationStatus,
)
from campusbridge_agent.clients.generated.models.task_list_item_view_matching_mode import (
    TaskListItemViewMatchingMode as MatchingMode,
)
from campusbridge_agent.clients.generated.models.task_list_item_view_status import (
    TaskListItemViewStatus as TaskStatus,
)
from campusbridge_agent.clients.generated.types import Unset
from campusbridge_agent.errors import AgentErrorCode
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
) -> dict[str, Any]:
    profile, reputation = await asyncio.gather(
        business.call(get_user_homepage.asyncio_detailed, context, user_id=user_id),
        business.call(summary.asyncio_detailed, context, user_id=user_id),
    )
    return {
        **project(profile, *PUBLIC_PROFILE_FIELDS),
        "reviewSummary": project(reputation, *REPUTATION_FIELDS),
    }


class Briefing:
    def __init__(self, business: BusinessApi) -> None:
        self.business = business

    async def read(self, context: AgentRuntimeContext) -> dict[str, Any]:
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
                "taskId": required(application.task_id),
                "applicationId": required(application.id),
                "title": or_else(item.task.title, None) if item.task else None,
            }
            for item in applications
            if (application := item.application) and application.status == ApplicationStatus.PENDING
        ]

        recruiting = or_else(open_tasks.items, [])[:10]
        for item in recruiting:
            if item.matching_mode == MatchingMode.APPLICATION and item.status == TaskStatus.OPEN:
                candidates = await call(
                    list_applications.asyncio_detailed, context, task_id=required(item.id)
                )
                pending_applications.extend(
                    {
                        "taskId": required(item.id),
                        "applicationId": required(candidate.application_id),
                        "title": or_else(item.title, None),
                    }
                    for candidate in candidates
                    if candidate.status == ApplicationStatus.PENDING
                )

        return clipped(
            {
                "unreadCount": or_else(counts.unread_count, 0),
                "notifications": [
                    project(item, "id", "title", "type", "createdAt")
                    for item in or_else(notifications.items, [])
                ],
                "pendingApplications": pending_applications,
                "pendingConfirmations": [
                    {
                        "fulfillmentId": required(item.fulfillment.id),
                        "task": project(item.task, "id", "title"),
                    }
                    for item in or_else(confirmations.items, [])
                    if not isinstance(item.fulfillment, Unset)
                ],
                "checkedInToday": or_else(points.checked_in_today, True),
                "expiringTasks": [
                    project(item, *CARD_FIELDS)
                    for item in recruiting
                    if item.deadline
                    and now < parse_timestamp(item.deadline) <= now + timedelta(hours=24)
                ],
            }
        )


def overview_tools(business: BusinessApi, briefing: Briefing) -> list[BaseTool]:
    @tool
    async def get_user_public_profile(
        user_id: PositiveId, runtime: ToolRuntime[AgentRuntimeContext]
    ) -> dict[str, Any]:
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
                    project(item, *PUBLIC_REVIEW_FIELDS) for item in or_else(reviews.items, [])[:5]
                ],
            }
        )

    @tool
    async def get_my_pending_briefing(runtime: ToolRuntime[AgentRuntimeContext]) -> dict[str, Any]:
        """汇总未读通知、待处理申请、待确认履约、将截止的招募及当日签到。"""
        return await briefing.read(runtime.context)

    @tool
    async def daily_check_in(runtime: ToolRuntime[AgentRuntimeContext]) -> dict[str, Any]:
        """执行北京时间今日签到，成功增加 5 积分，重复签到返回当日已签到。"""
        try:
            result = await business.call(check_in.asyncio_detailed, runtime.context)
        except BusinessApiError as exc:
            if exc.code != AgentErrorCode.ALREADY_CHECKED_IN_TODAY:
                raise
            return {"code": exc.code, "checkedInToday": True}
        return {"checkedInToday": True, **project(result, "balance", "points", "reward")}

    return [get_user_public_profile, get_my_pending_briefing, daily_check_in]
