import asyncio

from langchain.tools import tool
from langgraph.types import Command
from pydantic import StrictBool

from campusbridge_agent.clients.business_api import BusinessApi, or_else, required
from campusbridge_agent.clients.generated.api.notifications import list_1 as list_notifications
from campusbridge_agent.clients.generated.api.notifications import unread_count
from campusbridge_agent.clients.generated.api.points import account
from campusbridge_agent.clients.generated.api.public_reviews import list_ as public_reviews
from campusbridge_agent.clients.generated.api.reviews import list_reviews
from campusbridge_agent.clients.generated.api.tasks import pending_task_count, task_overview
from campusbridge_agent.clients.generated.api.users import (
    get_user_homepage,
    search_users,
)
from campusbridge_agent.clients.generated.api.verifications import get_my_verification
from campusbridge_agent.clients.generated.models.public_review_view import PublicReviewView
from campusbridge_agent.clients.generated.models.review_view import ReviewView
from campusbridge_agent.clients.generated.models.user_homepage_view import UserHomepageView
from campusbridge_agent.clients.generated.models.user_search_view import UserSearchView
from campusbridge_agent.schemas import Page, PositiveId, Size
from campusbridge_agent.tools.common import BusinessTool, ToolData, json_fields, paged, tool_result
from campusbridge_agent.tools.state import (
    BusinessRuntime,
)


def public_profile(user: UserHomepageView | UserSearchView) -> ToolData:
    return json_fields(
        user_id=user.user_id,
        nickname=user.nickname,
        avatar_url=user.avatar_url,
        campus=user.campus,
        verified=user.verified,
        followed_by_current_user=user.followed_by_current_user,
    )


def reputation(user: UserHomepageView) -> ToolData:
    summary = user.review_summary
    if not summary:
        return {}
    return json_fields(
        average_rating=summary.average_rating,
        provider_review_count=summary.provider_review_count,
        provider_breach_count=summary.provider_breach_count,
        requester_review_count=summary.requester_review_count,
        requester_breach_count=summary.requester_breach_count,
        requester_completed_count=summary.requester_completed_count,
        requester_positive_rate=summary.requester_positive_rate,
        provider_completed_count=summary.provider_completed_count,
        provider_positive_rate=summary.provider_positive_rate,
    )


def review_summary(review: PublicReviewView | ReviewView) -> ToolData:
    return json_fields(
        id=review.id,
        rating=review.rating,
        reviewee_role=review.reviewee_role,
        comment=review.comment,
        created_at=review.created_at,
    )


def overview_tools(business: BusinessApi) -> list[BusinessTool]:
    @tool
    async def get_my_account_overview(runtime: BusinessRuntime) -> Command[str]:
        """读取本人当前账户、实名状态、信用和积分签到情况。"""
        context = runtime.context
        profile, points, verification = await asyncio.gather(
            business.call(
                context,
                get_user_homepage.asyncio_detailed(client=business.client, user_id=context.user_id),
            ),
            business.call(context, account.asyncio_detailed(client=business.client)),
            business.call(
                context, get_my_verification.asyncio_detailed(client=business.client), optional=True
            ),
        )
        return tool_result(
            runtime,
            {
                **json_fields(
                    nickname=profile.nickname,
                    campus=profile.campus,
                    verified=profile.verified,
                ),
                "reviewSummary": reputation(profile),
                **json_fields(
                    balance=points.balance,
                    frozen_balance=points.frozen_balance,
                    checked_in_today=points.checked_in_today,
                ),
                "verification": json_fields(
                    status=verification.status,
                    reject_reason=verification.reject_reason,
                )
                if verification
                else {},
            },
        )

    @tool
    async def get_user_public_profile(
        user_id: PositiveId, runtime: BusinessRuntime
    ) -> Command[str]:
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
        return tool_result(
            runtime,
            {
                **public_profile(profile),
                **json_fields(
                    following_count=profile.following_count,
                    follower_count=profile.follower_count,
                    mutual_follow=profile.mutual_follow,
                ),
                "reviewSummary": reputation(profile),
                "recentReviews": [
                    {
                        **review_summary(item),
                        **json_fields(
                            reviewer_nickname=item.reviewer_nickname,
                            task_title=item.task_title,
                        ),
                    }
                    for item in or_else(reviews.items, [])[:5]
                ],
            },
        )

    @tool
    async def list_unread_notifications(
        runtime: BusinessRuntime,
    ) -> Command[str]:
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
        return tool_result(
            runtime,
            {
                "unreadCount": required(counts.unread_count),
                "notifications": [
                    json_fields(
                        id=item.id,
                        title=item.title,
                        content=item.content,
                        type=item.type_,
                        related_type=item.related_type,
                        related_id=item.related_id,
                        created_at=item.created_at,
                    )
                    for item in or_else(notifications.items, [])
                ],
            },
        )

    @tool
    async def list_pending_tasks(
        runtime: BusinessRuntime,
        page: Page = 1,
        size: Size = 5,
        count_only: StrictBool = False,
    ) -> Command[str]:
        """查询本人待办及当前责任，数量与未读通知无关。仅询问数量时使用 count_only。"""
        if count_only:
            return tool_result(
                runtime,
                {
                    "total": await business.call(
                        runtime.context, pending_task_count.asyncio_detailed(client=business.client)
                    )
                },
            )
        result = await business.call(
            runtime.context,
            task_overview.asyncio_detailed(client=business.client, page=page, size=size),
        )
        return tool_result(
            runtime,
            paged(
                result,
                lambda row: json_fields(
                    task_id=row.task_id,
                    title=row.title,
                    my_role=row.my_role,
                    task_status=row.task_status,
                    next_action=row.next_action,
                    due_at=row.due_at,
                    delivery_deadline=row.delivery_deadline,
                    cancellation_at=row.cancellation_at,
                    negotiation_id=row.negotiation_id,
                    proof_id=row.proof_id,
                    candidate_count=row.candidate_count,
                    peer_name=row.peer_name,
                    reward_type=row.reward_type,
                    reward_amount=row.reward_amount,
                ),
                size=size,
            ),
        )

    @tool
    async def search_users_by_nickname(
        keyword: str,
        runtime: BusinessRuntime,
        page: Page = 1,
        size: Size = 5,
    ) -> Command[str]:
        """按昵称搜索用户，查看校区、院系、简介和关注状态。"""
        users = await business.call(
            runtime.context,
            search_users.asyncio_detailed(
                client=business.client, keyword=keyword, page=page, size=size
            ),
        )
        return tool_result(
            runtime,
            paged(
                users,
                lambda user: {
                    **public_profile(user),
                    **json_fields(
                        bio=user.bio,
                        college=user.college,
                    ),
                },
                size=size,
            ),
        )

    @tool
    async def get_task_reviews(
        task_id: PositiveId,
        runtime: BusinessRuntime,
    ) -> Command[str]:
        """按任务查询双方可见的履约评价。"""
        reviews = await business.call(
            runtime.context, list_reviews.asyncio_detailed(client=business.client, task_id=task_id)
        )
        return tool_result(
            runtime,
            {
                "taskId": task_id,
                "items": [
                    {
                        **review_summary(item),
                        **json_fields(
                            reviewer_id=item.reviewer_id,
                            reviewee_id=item.reviewee_id,
                            task_id=item.task_id,
                        ),
                    }
                    for item in reviews
                ],
            },
        )

    return [
        BusinessTool(get_my_account_overview),
        BusinessTool(get_user_public_profile),
        BusinessTool(list_unread_notifications),
        BusinessTool(list_pending_tasks),
        BusinessTool(search_users_by_nickname),
        BusinessTool(get_task_reviews),
    ]
