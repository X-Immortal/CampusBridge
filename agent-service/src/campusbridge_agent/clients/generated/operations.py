"""Generated from docs/openapi.yaml by scripts/generate_business_client.py."""

from typing import NamedTuple

from ..business_api import Operation
from .api.chat import list_conversations, list_messages, read_message_image
from .api.community import (
    create_post_with_images,
    create_reply,
    get_post_detail,
    list_children,
    list_posts,
    list_replies,
    locate_reply,
    read_image_1,
)
from .api.disputes import detail, evidence, image, open_with_images
from .api.follows import followers, following
from .api.notifications import get_notification, list_1, unread_count
from .api.points import account
from .api.public_reviews import list_
from .api.reviews import create_review, list_reviews
from .api.task_applications import (
    accept_application,
    create_application,
    list_applications,
    page_my_applications,
    withdraw_application,
)
from .api.tasks import (
    accept_direct,
    cancel_task,
    confirm_completion,
    create_task,
    create_task_draft,
    delete_task_draft,
    edit_task,
    extend_task,
    get_task_detail,
    get_task_draft,
    handle_negotiation,
    list_my_tasks,
    list_tasks,
    page_task_drafts,
    pending_task_count,
    propose_negotiation,
    publish_task_draft,
    read_completion_image,
    reject_completion,
    submit_completion_with_images,
    task_overview,
    update_task_draft,
)
from .api.users import get_my_profile, get_user_homepage, read_avatar, search_users
from .api.verifications import get_my_verification
from .models import (
    AppliedTaskView,
    CompletionProofView,
    ConversationView,
    DisputeView,
    MessagePage,
    MessagePost,
    MessageReply,
    MessageTask,
    MessageUser,
    NegotiationView,
    NotificationActor,
    NotificationUnreadView,
    NotificationView,
    PagedResultConversationView,
    PagedResultMyTaskApplicationView,
    PagedResultNotificationView,
    PagedResultPostView,
    PagedResultPublicReviewView,
    PagedResultReplyView,
    PagedResultTaskDraftView,
    PagedResultTaskListItemView,
    PagedResultTaskOverviewItem,
    PagedResultUserFollowView,
    PagedResultUserSearchView,
    PointAccountView,
    PostDetailView,
    PostView,
    PublicReviewView,
    ReplyLocation,
    ReplyView,
    ReviewView,
    TaskApplicationView,
    TaskCandidateView,
    TaskDetailView,
    TaskDisputeView,
    TaskDraftView,
    TaskListItemView,
    TaskOverviewItem,
    TaskReputation,
    TaskView,
    UserFollowView,
    UserHomepageView,
    UserProfileView,
    UserSearchView,
    VerificationDetail,
)
from .types import UNSET

type BusinessResult = (
    CompletionProofView
    | DisputeView
    | MessagePage
    | NegotiationView
    | None
    | NotificationUnreadView
    | NotificationView
    | PagedResultConversationView
    | PagedResultMyTaskApplicationView
    | PagedResultNotificationView
    | PagedResultPostView
    | PagedResultPublicReviewView
    | PagedResultReplyView
    | PagedResultTaskDraftView
    | PagedResultTaskListItemView
    | PagedResultTaskOverviewItem
    | PagedResultUserFollowView
    | PagedResultUserSearchView
    | PointAccountView
    | PostDetailView
    | PostView
    | ReplyLocation
    | ReplyView
    | ReviewView
    | TaskApplicationView
    | TaskDetailView
    | TaskDisputeView
    | TaskDraftView
    | TaskView
    | UserHomepageView
    | UserProfileView
    | VerificationDetail
    | int
    | list[ReviewView]
    | list[TaskCandidateView]
)

RESOURCE_URIS: dict[type, str] = {
    TaskView: "cb://task/{id}",
    TaskDetailView: "cb://task/{id}",
    TaskListItemView: "cb://task/{id}",
    AppliedTaskView: "cb://task/{id}",
    TaskOverviewItem: "cb://task/{taskId}",
    MessageTask: "cb://task/{taskId}",
    TaskDraftView: "cb://draft/{id}",
    PostView: "cb://post/{id}",
    MessagePost: "cb://post/{postId}",
    UserProfileView: "cb://user/{userId}",
    UserHomepageView: "cb://user/{userId}",
    UserFollowView: "cb://user/{userId}",
    UserSearchView: "cb://user/{userId}",
    MessageUser: "cb://user/{userId}",
    TaskReputation: "cb://user/{userId}",
    NotificationActor: "cb://user/{id}",
    NotificationView: "cb://notification/{id}",
    ReplyView: "cb://reply/{postId}/{id}",
    MessageReply: "cb://reply/{postId}/{replyId}",
    TaskApplicationView: "cb://application/{taskId}/{id}",
    TaskCandidateView: "cb://application/{taskId}/{applicationId}",
    CompletionProofView: "cb://proof/{taskId}/{id}",
    NegotiationView: "cb://negotiation/{taskId}/{id}",
}
TASK_SCOPED = (
    TaskCandidateView,
    NegotiationView,
)
AVATAR_FIELDS: dict[type, tuple[str, str]] = {
    UserProfileView: ("avatarUrl", "userId"),
    UserHomepageView: ("avatarUrl", "userId"),
    UserSearchView: ("avatarUrl", "userId"),
    UserFollowView: ("avatarUrl", "userId"),
    NotificationActor: ("avatarUrl", "id"),
    TaskCandidateView: ("avatarUrl", "applicantId"),
    PostView: ("authorAvatarUrl", "authorId"),
    ReplyView: ("authorAvatarUrl", "authorId"),
    PublicReviewView: ("reviewerAvatarUrl", "reviewerId"),
    ConversationView: ("peerAvatarUrl", "peerUserId"),
}


class ImageTool(NamedTuple):
    uri: str
    receipt: str


IMAGE_TOOLS = {
    "read_user_avatar": ImageTool("cb://user/{userId}/avatar", "已查看用户头像"),
    "read_message_image": ImageTool(
        "cb://message/{conversationId}/{messageId}/image/{fileId}", "已查看私聊图片"
    ),
    "read_post_image": ImageTool("cb://post/{postId}/image/{fileId}", "已查看帖子图片"),
    "read_completion_image": ImageTool(
        "cb://proof/{taskId}/{proofId}/image/{fileId}", "已查看交付凭证图片"
    ),
    "read_dispute_image": ImageTool("cb://dispute/{id}/image/{fileId}", "已查看争议举证图片"),
}

OPERATIONS: dict[str, Operation[BusinessResult]] = {
    "read_user_avatar": Operation(
        summary="读取用户头像",
        writing=False,
        schema={
            "type": "object",
            "properties": {"userId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0}},
            "required": ["userId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: read_avatar.asyncio_detailed(
            client=client,
            user_id=args["userId"],
        ),
    ),
    "list_conversations": Operation(
        summary="分页查询本人会话",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "page": {
                    "type": "integer",
                    "format": "int32",
                    "default": 1,
                    "description": "页码，从 1 开始",
                    "minimum": 1,
                },
                "size": {
                    "type": "integer",
                    "format": "int32",
                    "default": 20,
                    "description": "每页条数",
                    "maximum": 100,
                    "minimum": 1,
                },
            },
            "required": [],
            "additionalProperties": False,
        },
        invoke=lambda client, args: list_conversations.asyncio_detailed(
            client=client,
            page=args["page"] if "page" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "list_messages": Operation(
        summary="按游标查询会话消息。使用消息的 conversationId、id 和 content 中图片的 fileId 调用 read_message_image，消息 id 对应 messageId",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "conversationId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "beforeId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "afterId": {"type": "integer", "format": "int64", "minimum": 0},
                "size": {"type": "integer", "format": "int32", "maximum": 100, "minimum": 1},
            },
            "required": ["conversationId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: list_messages.asyncio_detailed(
            client=client,
            conversation_id=args["conversationId"],
            before_id=args["beforeId"] if "beforeId" in args else UNSET,
            after_id=args["afterId"] if "afterId" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "read_message_image": Operation(
        summary="读取私聊图片",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "conversationId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "messageId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "fileId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
            },
            "required": ["conversationId", "messageId", "fileId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: read_message_image.asyncio_detailed(
            client=client,
            conversation_id=args["conversationId"],
            message_id=args["messageId"],
            file_id=args["fileId"],
        ),
    ),
    "read_post_image": Operation(
        summary="读取帖子图片",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "postId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "fileId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
            },
            "required": ["postId", "fileId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: read_image_1.asyncio_detailed(
            client=client,
            post_id=args["postId"],
            file_id=args["fileId"],
        ),
    ),
    "read_completion_image": Operation(
        summary="读取完成凭证图片",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "proofId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "fileId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
            },
            "required": ["taskId", "proofId", "fileId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: read_completion_image.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
            proof_id=args["proofId"],
            file_id=args["fileId"],
        ),
    ),
    "get_dispute_detail": Operation(
        summary="读取履约争议详情。id 为任务详情中的争议编号，images 中的 file.id 用于查看举证图片",
        writing=False,
        schema={
            "type": "object",
            "properties": {"id": {"type": "integer", "format": "int64", "exclusiveMinimum": 0}},
            "required": ["id"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: detail.asyncio_detailed(
            client=client,
            id=args["id"],
        ),
    ),
    "read_dispute_image": Operation(
        summary="读取争议举证图片",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "id": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "fileId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
            },
            "required": ["id", "fileId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: image.asyncio_detailed(
            client=client,
            id=args["id"],
            file_id=args["fileId"],
        ),
    ),
    "get_my_profile": Operation(
        summary="查询本人资料",
        writing=False,
        schema={"type": "object", "properties": {}, "required": [], "additionalProperties": False},
        invoke=lambda client, args: get_my_profile.asyncio_detailed(
            client=client,
        ),
    ),
    "get_my_points": Operation(
        summary="查询本人积分账户",
        writing=False,
        schema={"type": "object", "properties": {}, "required": [], "additionalProperties": False},
        invoke=lambda client, args: account.asyncio_detailed(
            client=client,
        ),
    ),
    "get_my_verification": Operation(
        summary="查询本人实名认证记录",
        writing=False,
        schema={"type": "object", "properties": {}, "required": [], "additionalProperties": False},
        invoke=lambda client, args: get_my_verification.asyncio_detailed(
            client=client,
        ),
    ),
    "get_user_public_profile": Operation(
        summary="读取用户公开主页",
        writing=False,
        schema={
            "type": "object",
            "properties": {"userId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0}},
            "required": ["userId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: get_user_homepage.asyncio_detailed(
            client=client,
            user_id=args["userId"],
        ),
    ),
    "list_user_following": Operation(
        summary="分页查询用户关注列表",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "userId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "page": {
                    "type": "integer",
                    "format": "int32",
                    "default": 1,
                    "description": "页码，从 1 开始",
                    "minimum": 1,
                },
                "size": {
                    "type": "integer",
                    "format": "int32",
                    "default": 20,
                    "description": "每页条数",
                    "maximum": 100,
                    "minimum": 1,
                },
            },
            "required": ["userId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: following.asyncio_detailed(
            client=client,
            user_id=args["userId"],
            page=args["page"] if "page" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "list_user_followers": Operation(
        summary="分页查询用户粉丝列表",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "userId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "page": {
                    "type": "integer",
                    "format": "int32",
                    "default": 1,
                    "description": "页码，从 1 开始",
                    "minimum": 1,
                },
                "size": {
                    "type": "integer",
                    "format": "int32",
                    "default": 20,
                    "description": "每页条数",
                    "maximum": 100,
                    "minimum": 1,
                },
            },
            "required": ["userId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: followers.asyncio_detailed(
            client=client,
            user_id=args["userId"],
            page=args["page"] if "page" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "list_user_reviews": Operation(
        summary="分页查询用户收到的评价",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "userId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "page": {
                    "type": "integer",
                    "format": "int32",
                    "default": 1,
                    "description": "页码，从 1 开始",
                    "minimum": 1,
                },
                "size": {
                    "type": "integer",
                    "format": "int32",
                    "default": 20,
                    "description": "每页条数",
                    "maximum": 100,
                    "minimum": 1,
                },
            },
            "required": ["userId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: list_.asyncio_detailed(
            client=client,
            user_id=args["userId"],
            page=args["page"] if "page" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "search_users_by_nickname": Operation(
        summary="按昵称搜索已启用用户",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "keyword": {"type": "string", "maxLength": 200, "minLength": 0},
                "page": {
                    "type": "integer",
                    "format": "int32",
                    "default": 1,
                    "description": "页码，从 1 开始",
                    "minimum": 1,
                },
                "size": {
                    "type": "integer",
                    "format": "int32",
                    "default": 20,
                    "description": "每页条数",
                    "maximum": 100,
                    "minimum": 1,
                },
            },
            "required": [],
            "additionalProperties": False,
        },
        invoke=lambda client, args: search_users.asyncio_detailed(
            client=client,
            keyword=args["keyword"] if "keyword" in args else UNSET,
            page=args["page"] if "page" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "list_notifications": Operation(
        summary="分页查询本人通知",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "unreadOnly": {"type": "boolean"},
                "category": {"type": "string", "enum": ["TASK", "SOCIAL", "SYSTEM"]},
                "types": {
                    "type": "array",
                    "items": {
                        "type": "string",
                        "description": "站内通知的业务类型",
                        "enum": [
                            "ACCOUNT_DISABLED",
                            "ACCOUNT_ENABLED",
                            "APPLICATION_ACCEPTED",
                            "APPLICATION_CREATED",
                            "APPLICATION_REJECTED",
                            "COMPLETION_CONFIRMED",
                            "COMPLETION_REJECTED",
                            "CONFIRMATION_TIMEOUT_COMPLETED",
                            "CONFIRMATION_TIMEOUT_REMINDER",
                            "CONTENT_REVIEWED",
                            "NEGOTIATION_REQUESTED",
                            "NEGOTIATION_ACCEPTED",
                            "NEGOTIATION_REJECTED",
                            "NEGOTIATION_WITHDRAWN",
                            "NEGOTIATION_EXPIRED",
                            "DELIVERY_TIMEOUT_CANCELLED",
                            "DELIVERY_REMINDER",
                            "DELIVERY_OVERDUE",
                            "DELIVERY_EXTENDED",
                            "DIRECT_ACCEPTED",
                            "DISPUTE_OPENED",
                            "DISPUTE_RESOLVED",
                            "OPEN_TIMEOUT_CANCELLED",
                            "TASK_CANCELLED",
                            "POST_REPLY",
                            "PROOF_SUBMITTED",
                            "APPLICATION_CANCELLED",
                            "REPLY_PINNED",
                            "REPORT_RESOLVED",
                            "REVIEW_RECEIVED",
                            "USER_FOLLOWED",
                            "VERIFICATION_REVIEWED",
                            "WELCOME",
                        ],
                    },
                    "uniqueItems": True,
                },
                "keyword": {"type": "string", "maxLength": 100, "minLength": 0},
                "page": {
                    "type": "integer",
                    "format": "int32",
                    "default": 1,
                    "description": "页码，从 1 开始",
                    "minimum": 1,
                },
                "size": {
                    "type": "integer",
                    "format": "int32",
                    "default": 20,
                    "description": "每页条数",
                    "maximum": 100,
                    "minimum": 1,
                },
            },
            "required": [],
            "additionalProperties": False,
        },
        invoke=lambda client, args: list_1.asyncio_detailed(
            client=client,
            unread_only=args["unreadOnly"] if "unreadOnly" in args else UNSET,
            category=list_1.List1Category(args["category"]) if "category" in args else UNSET,
            types=[list_1.List1TypesItem(item) for item in args["types"]]
            if "types" in args
            else UNSET,
            keyword=args["keyword"] if "keyword" in args else UNSET,
            page=args["page"] if "page" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "get_notification": Operation(
        summary="读取本人单条通知",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "notificationId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0}
            },
            "required": ["notificationId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: get_notification.asyncio_detailed(
            client=client,
            notification_id=args["notificationId"],
        ),
    ),
    "get_unread_count": Operation(
        summary="查询未读通知数",
        writing=False,
        schema={"type": "object", "properties": {}, "required": [], "additionalProperties": False},
        invoke=lambda client, args: unread_count.asyncio_detailed(
            client=client,
        ),
    ),
    "get_pending_task_count": Operation(
        summary="查询本人待处理任务数",
        writing=False,
        schema={"type": "object", "properties": {}, "required": [], "additionalProperties": False},
        invoke=lambda client, args: pending_task_count.asyncio_detailed(
            client=client,
        ),
    ),
    "list_pending_tasks": Operation(
        summary="分页查看本人待处理任务",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "page": {
                    "type": "integer",
                    "format": "int32",
                    "default": 1,
                    "description": "页码，从 1 开始",
                    "minimum": 1,
                },
                "size": {
                    "type": "integer",
                    "format": "int32",
                    "default": 20,
                    "description": "每页条数",
                    "maximum": 100,
                    "minimum": 1,
                },
            },
            "required": [],
            "additionalProperties": False,
        },
        invoke=lambda client, args: task_overview.asyncio_detailed(
            client=client,
            page=args["page"] if "page" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "list_my_task_drafts": Operation(
        summary="分页查询本人任务草稿。需要完成校园实名认证",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "keyword": {"type": "string"},
                "sortBy": {"type": "string", "enum": ["NEWEST", "OLDEST"]},
                "page": {
                    "type": "integer",
                    "format": "int32",
                    "default": 1,
                    "description": "页码，从 1 开始",
                    "minimum": 1,
                },
                "size": {
                    "type": "integer",
                    "format": "int32",
                    "default": 20,
                    "description": "每页条数",
                    "maximum": 100,
                    "minimum": 1,
                },
            },
            "required": [],
            "additionalProperties": False,
        },
        invoke=lambda client, args: page_task_drafts.asyncio_detailed(
            client=client,
            keyword=args["keyword"] if "keyword" in args else UNSET,
            sort_by=page_task_drafts.PageTaskDraftsSortBy(args["sortBy"])
            if "sortBy" in args
            else UNSET,
            page=args["page"] if "page" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "get_task_draft": Operation(
        summary="读取本人任务草稿。需要完成校园实名认证",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "draftId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0}
            },
            "required": ["draftId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: get_task_draft.asyncio_detailed(
            client=client,
            draft_id=args["draftId"],
        ),
    ),
    "create_task_draft": Operation(
        summary="保存新任务草稿。需要完成校园实名认证",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "campus": {
                    "oneOf": [
                        {"type": "string", "enum": ["仙林", "鼓楼", "浦口", "苏州"]},
                        {"type": "null"},
                    ]
                },
                "category": {
                    "oneOf": [
                        {
                            "type": "string",
                            "description": "任务品类",
                            "enum": ["ERRAND", "AGENCY", "TUTORING"],
                        },
                        {"type": "null"},
                    ]
                },
                "completionStandard": {
                    "type": ["string", "null"],
                    "maxLength": 500,
                    "minLength": 0,
                },
                "deadline": {"type": ["string", "null"], "format": "date-time"},
                "deliveryDeadline": {"type": ["string", "null"], "format": "date-time"},
                "deliveryLocation": {"type": ["string", "null"], "maxLength": 120, "minLength": 0},
                "description": {"type": ["string", "null"], "maxLength": 2000, "minLength": 0},
                "location": {"type": ["string", "null"], "maxLength": 120, "minLength": 0},
                "matchingMode": {
                    "description": "省略时沿用品类默认模式",
                    "oneOf": [
                        {
                            "type": "string",
                            "description": "接单模式",
                            "enum": ["DIRECT_ACCEPT", "APPLICATION"],
                        },
                        {"type": "null"},
                    ],
                },
                "requiresProof": {"type": ["boolean", "null"]},
                "rewardAmount": {
                    "type": ["integer", "null"],
                    "format": "int32",
                    "description": "线上支付任务正式提交时须填正整数金额（元）",
                    "exclusiveMinimum": 0,
                    "minimum": 1,
                },
                "rewardDescription": {
                    "type": ["string", "null"],
                    "description": "线下报酬正式提交时须填写说明，其他类型可留空",
                    "maxLength": 200,
                    "minLength": 0,
                },
                "rewardType": {
                    "oneOf": [
                        {
                            "type": "string",
                            "description": "任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）",
                            "enum": ["FREE", "ONLINE", "OFFLINE"],
                        },
                        {"type": "null"},
                    ]
                },
                "routeHint": {
                    "type": ["string", "null"],
                    "description": "私密交付提示，可填写联系方式",
                    "maxLength": 300,
                    "minLength": 0,
                },
                "title": {"type": ["string", "null"], "maxLength": 100, "minLength": 0},
            },
            "required": [],
            "additionalProperties": False,
        },
        invoke=lambda client, args: create_task_draft.asyncio_detailed(
            client=client,
            body=create_task_draft.SaveTaskDraftRequest.from_dict(args),
        ),
    ),
    "update_task_draft": Operation(
        summary="更新本人任务草稿。需要完成校园实名认证。全量替换草稿内容，请一并提交需要保留的字段",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "draftId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "draftVersion": {"type": "integer", "format": "int32", "exclusiveMinimum": 0},
                "campus": {
                    "oneOf": [
                        {"type": "string", "enum": ["仙林", "鼓楼", "浦口", "苏州"]},
                        {"type": "null"},
                    ]
                },
                "category": {
                    "oneOf": [
                        {
                            "type": "string",
                            "description": "任务品类",
                            "enum": ["ERRAND", "AGENCY", "TUTORING"],
                        },
                        {"type": "null"},
                    ]
                },
                "completionStandard": {
                    "type": ["string", "null"],
                    "maxLength": 500,
                    "minLength": 0,
                },
                "deadline": {"type": ["string", "null"], "format": "date-time"},
                "deliveryDeadline": {"type": ["string", "null"], "format": "date-time"},
                "deliveryLocation": {"type": ["string", "null"], "maxLength": 120, "minLength": 0},
                "description": {"type": ["string", "null"], "maxLength": 2000, "minLength": 0},
                "location": {"type": ["string", "null"], "maxLength": 120, "minLength": 0},
                "matchingMode": {
                    "description": "省略时沿用品类默认模式",
                    "oneOf": [
                        {
                            "type": "string",
                            "description": "接单模式",
                            "enum": ["DIRECT_ACCEPT", "APPLICATION"],
                        },
                        {"type": "null"},
                    ],
                },
                "requiresProof": {"type": ["boolean", "null"]},
                "rewardAmount": {
                    "type": ["integer", "null"],
                    "format": "int32",
                    "description": "线上支付任务正式提交时须填正整数金额（元）",
                    "exclusiveMinimum": 0,
                    "minimum": 1,
                },
                "rewardDescription": {
                    "type": ["string", "null"],
                    "description": "线下报酬正式提交时须填写说明，其他类型可留空",
                    "maxLength": 200,
                    "minLength": 0,
                },
                "rewardType": {
                    "oneOf": [
                        {
                            "type": "string",
                            "description": "任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）",
                            "enum": ["FREE", "ONLINE", "OFFLINE"],
                        },
                        {"type": "null"},
                    ]
                },
                "routeHint": {
                    "type": ["string", "null"],
                    "description": "私密交付提示，可填写联系方式",
                    "maxLength": 300,
                    "minLength": 0,
                },
                "title": {"type": ["string", "null"], "maxLength": 100, "minLength": 0},
            },
            "required": ["draftId", "draftVersion"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: update_task_draft.asyncio_detailed(
            client=client,
            draft_id=args["draftId"],
            draft_version=args["draftVersion"],
            body=update_task_draft.SaveTaskDraftRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "draftId",
                        "draftVersion",
                    }
                }
            ),
        ),
    ),
    "delete_task_draft": Operation(
        summary="删除本人任务草稿。需要完成校园实名认证",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "draftId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "draftVersion": {"type": "integer", "format": "int32", "exclusiveMinimum": 0},
            },
            "required": ["draftId", "draftVersion"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: delete_task_draft.asyncio_detailed(
            client=client,
            draft_id=args["draftId"],
            draft_version=args["draftVersion"],
        ),
    ),
    "publish_task_draft": Operation(
        summary="发布本人任务草稿。需要完成校园实名认证。提交发布时的完整任务内容",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "draftId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "draftVersion": {"type": "integer", "format": "int32", "exclusiveMinimum": 0},
                "campus": {"type": "string", "enum": ["仙林", "鼓楼", "浦口", "苏州"]},
                "category": {
                    "type": "string",
                    "description": "任务品类",
                    "enum": ["ERRAND", "AGENCY", "TUTORING"],
                },
                "completionStandard": {"type": "string", "maxLength": 500, "minLength": 1},
                "deadline": {"type": "string", "format": "date-time"},
                "deliveryDeadline": {"type": "string", "format": "date-time"},
                "deliveryLocation": {"type": ["string", "null"], "maxLength": 120, "minLength": 0},
                "description": {"type": "string", "maxLength": 2000, "minLength": 1},
                "location": {"type": "string", "maxLength": 120, "minLength": 1},
                "matchingMode": {
                    "description": "省略时沿用品类默认模式",
                    "oneOf": [
                        {
                            "type": "string",
                            "description": "接单模式",
                            "enum": ["DIRECT_ACCEPT", "APPLICATION"],
                        },
                        {"type": "null"},
                    ],
                },
                "requiresProof": {"type": "boolean"},
                "rewardAmount": {
                    "type": ["integer", "null"],
                    "format": "int32",
                    "description": "线上支付任务正式提交时须填正整数金额（元）",
                    "exclusiveMinimum": 0,
                    "minimum": 1,
                },
                "rewardDescription": {
                    "type": ["string", "null"],
                    "description": "线下报酬正式提交时须填写说明，其他类型可留空",
                    "maxLength": 200,
                    "minLength": 0,
                },
                "rewardType": {
                    "type": "string",
                    "description": "任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）",
                    "enum": ["FREE", "ONLINE", "OFFLINE"],
                },
                "routeHint": {
                    "type": ["string", "null"],
                    "description": "私密交付提示，可填写联系方式",
                    "maxLength": 300,
                    "minLength": 0,
                },
                "title": {"type": "string", "maxLength": 100, "minLength": 1},
            },
            "required": [
                "draftId",
                "draftVersion",
                "campus",
                "category",
                "completionStandard",
                "deadline",
                "deliveryDeadline",
                "description",
                "location",
                "requiresProof",
                "rewardType",
                "title",
            ],
            "additionalProperties": False,
        },
        invoke=lambda client, args: publish_task_draft.asyncio_detailed(
            client=client,
            draft_id=args["draftId"],
            draft_version=args["draftVersion"],
            body=publish_task_draft.CreateTaskRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "draftId",
                        "draftVersion",
                    }
                }
            ),
        ),
    ),
    "publish_task": Operation(
        summary="发布任务。需要完成校园实名认证",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "campus": {"type": "string", "enum": ["仙林", "鼓楼", "浦口", "苏州"]},
                "category": {
                    "type": "string",
                    "description": "任务品类",
                    "enum": ["ERRAND", "AGENCY", "TUTORING"],
                },
                "completionStandard": {"type": "string", "maxLength": 500, "minLength": 1},
                "deadline": {"type": "string", "format": "date-time"},
                "deliveryDeadline": {"type": "string", "format": "date-time"},
                "deliveryLocation": {"type": ["string", "null"], "maxLength": 120, "minLength": 0},
                "description": {"type": "string", "maxLength": 2000, "minLength": 1},
                "location": {"type": "string", "maxLength": 120, "minLength": 1},
                "matchingMode": {
                    "description": "省略时沿用品类默认模式",
                    "oneOf": [
                        {
                            "type": "string",
                            "description": "接单模式",
                            "enum": ["DIRECT_ACCEPT", "APPLICATION"],
                        },
                        {"type": "null"},
                    ],
                },
                "requiresProof": {"type": "boolean"},
                "rewardAmount": {
                    "type": ["integer", "null"],
                    "format": "int32",
                    "description": "线上支付任务正式提交时须填正整数金额（元）",
                    "exclusiveMinimum": 0,
                    "minimum": 1,
                },
                "rewardDescription": {
                    "type": ["string", "null"],
                    "description": "线下报酬正式提交时须填写说明，其他类型可留空",
                    "maxLength": 200,
                    "minLength": 0,
                },
                "rewardType": {
                    "type": "string",
                    "description": "任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）",
                    "enum": ["FREE", "ONLINE", "OFFLINE"],
                },
                "routeHint": {
                    "type": ["string", "null"],
                    "description": "私密交付提示，可填写联系方式",
                    "maxLength": 300,
                    "minLength": 0,
                },
                "title": {"type": "string", "maxLength": 100, "minLength": 1},
            },
            "required": [
                "campus",
                "category",
                "completionStandard",
                "deadline",
                "deliveryDeadline",
                "description",
                "location",
                "requiresProof",
                "rewardType",
                "title",
            ],
            "additionalProperties": False,
        },
        invoke=lambda client, args: create_task.asyncio_detailed(
            client=client,
            body=create_task.CreateTaskRequest.from_dict(args),
        ),
    ),
    "edit_task": Operation(
        summary="修改招募中的任务约定。需要完成校园实名认证。提交修改后的完整任务约定",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "campus": {"type": "string", "enum": ["仙林", "鼓楼", "浦口", "苏州"]},
                "category": {
                    "type": "string",
                    "description": "任务品类",
                    "enum": ["ERRAND", "AGENCY", "TUTORING"],
                },
                "completionStandard": {"type": "string", "maxLength": 500, "minLength": 1},
                "deadline": {"type": "string", "format": "date-time"},
                "deliveryDeadline": {"type": "string", "format": "date-time"},
                "deliveryLocation": {"type": ["string", "null"], "maxLength": 120, "minLength": 0},
                "description": {"type": "string", "maxLength": 2000, "minLength": 1},
                "location": {"type": "string", "maxLength": 120, "minLength": 1},
                "matchingMode": {
                    "description": "省略时沿用品类默认模式",
                    "oneOf": [
                        {
                            "type": "string",
                            "description": "接单模式",
                            "enum": ["DIRECT_ACCEPT", "APPLICATION"],
                        },
                        {"type": "null"},
                    ],
                },
                "requiresProof": {"type": "boolean"},
                "rewardAmount": {
                    "type": ["integer", "null"],
                    "format": "int32",
                    "description": "线上支付任务正式提交时须填正整数金额（元）",
                    "exclusiveMinimum": 0,
                    "minimum": 1,
                },
                "rewardDescription": {
                    "type": ["string", "null"],
                    "description": "线下报酬正式提交时须填写说明，其他类型可留空",
                    "maxLength": 200,
                    "minLength": 0,
                },
                "rewardType": {
                    "type": "string",
                    "description": "任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）",
                    "enum": ["FREE", "ONLINE", "OFFLINE"],
                },
                "routeHint": {
                    "type": ["string", "null"],
                    "description": "私密交付提示，可填写联系方式",
                    "maxLength": 300,
                    "minLength": 0,
                },
                "termsVersion": {"type": "integer", "format": "int32", "exclusiveMinimum": 0},
                "title": {"type": "string", "maxLength": 100, "minLength": 1},
            },
            "required": [
                "taskId",
                "campus",
                "category",
                "completionStandard",
                "deadline",
                "deliveryDeadline",
                "description",
                "location",
                "requiresProof",
                "rewardType",
                "termsVersion",
                "title",
            ],
            "additionalProperties": False,
        },
        invoke=lambda client, args: edit_task.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
            body=edit_task.EditTaskRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "taskId",
                    }
                }
            ),
        ),
    ),
    "cancel_task": Operation(
        summary="取消待审或招募中的任务",
        writing=True,
        schema={
            "type": "object",
            "properties": {"taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0}},
            "required": ["taskId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: cancel_task.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
        ),
    ),
    "search_open_tasks": Operation(
        summary="查询公开招募任务",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "keyword": {"type": "string"},
                "category": {
                    "type": "string",
                    "description": "任务品类",
                    "enum": ["ERRAND", "AGENCY", "TUTORING"],
                },
                "campus": {"type": "string", "enum": ["仙林", "鼓楼", "浦口", "苏州"]},
                "rewardType": {
                    "type": "string",
                    "description": "任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）",
                    "enum": ["FREE", "ONLINE", "OFFLINE"],
                },
                "sortBy": {
                    "type": "string",
                    "enum": [
                        "NEWEST",
                        "OLDEST",
                        "CREATED_AT_DESC",
                        "DEADLINE_ASC",
                        "DEADLINE_DESC",
                    ],
                },
                "page": {
                    "type": "integer",
                    "format": "int32",
                    "default": 1,
                    "description": "页码，从 1 开始",
                    "minimum": 1,
                },
                "size": {
                    "type": "integer",
                    "format": "int32",
                    "default": 20,
                    "description": "每页条数",
                    "maximum": 100,
                    "minimum": 1,
                },
            },
            "required": [],
            "additionalProperties": False,
        },
        invoke=lambda client, args: list_tasks.asyncio_detailed(
            client=client,
            keyword=args["keyword"] if "keyword" in args else UNSET,
            category=list_tasks.ListTasksCategory(args["category"])
            if "category" in args
            else UNSET,
            campus=list_tasks.ListTasksCampus(args["campus"]) if "campus" in args else UNSET,
            reward_type=list_tasks.ListTasksRewardType(args["rewardType"])
            if "rewardType" in args
            else UNSET,
            sort_by=list_tasks.ListTasksSortBy(args["sortBy"]) if "sortBy" in args else UNSET,
            page=args["page"] if "page" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "get_task_detail": Operation(
        summary="读取任务详情",
        writing=False,
        schema={
            "type": "object",
            "properties": {"taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0}},
            "required": ["taskId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: get_task_detail.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
        ),
    ),
    "list_my_tasks": Operation(
        summary="查询个人任务工作台",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "status": {
                    "type": "string",
                    "description": "任务状态",
                    "enum": [
                        "PENDING_REVIEW",
                        "OPEN",
                        "IN_PROGRESS",
                        "PENDING_CONFIRMATION",
                        "DISPUTED",
                        "COMPLETED",
                        "CANCELLED",
                        "REJECTED",
                    ],
                },
                "role": {"type": "string", "enum": ["REQUESTER", "PROVIDER"]},
                "keyword": {"type": "string"},
                "category": {
                    "type": "string",
                    "description": "任务品类",
                    "enum": ["ERRAND", "AGENCY", "TUTORING"],
                },
                "campus": {"type": "string", "enum": ["仙林", "鼓楼", "浦口", "苏州"]},
                "rewardType": {
                    "type": "string",
                    "description": "任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）",
                    "enum": ["FREE", "ONLINE", "OFFLINE"],
                },
                "sortBy": {
                    "type": "string",
                    "enum": [
                        "NEWEST",
                        "OLDEST",
                        "CREATED_AT_DESC",
                        "DEADLINE_ASC",
                        "DEADLINE_DESC",
                    ],
                },
                "page": {
                    "type": "integer",
                    "format": "int32",
                    "default": 1,
                    "description": "页码，从 1 开始",
                    "minimum": 1,
                },
                "size": {
                    "type": "integer",
                    "format": "int32",
                    "default": 20,
                    "description": "每页条数",
                    "maximum": 100,
                    "minimum": 1,
                },
            },
            "required": [],
            "additionalProperties": False,
        },
        invoke=lambda client, args: list_my_tasks.asyncio_detailed(
            client=client,
            status=list_my_tasks.ListMyTasksStatus(args["status"]) if "status" in args else UNSET,
            role=list_my_tasks.ListMyTasksRole(args["role"]) if "role" in args else UNSET,
            keyword=args["keyword"] if "keyword" in args else UNSET,
            category=list_my_tasks.ListMyTasksCategory(args["category"])
            if "category" in args
            else UNSET,
            campus=list_my_tasks.ListMyTasksCampus(args["campus"]) if "campus" in args else UNSET,
            reward_type=list_my_tasks.ListMyTasksRewardType(args["rewardType"])
            if "rewardType" in args
            else UNSET,
            sort_by=list_my_tasks.ListMyTasksSortBy(args["sortBy"]) if "sortBy" in args else UNSET,
            page=args["page"] if "page" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "list_my_applications": Operation(
        summary="分页查询本人接单申请",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "status": {
                    "type": "string",
                    "enum": ["PENDING", "ACCEPTED", "REJECTED", "WITHDRAWN", "CANCELLED"],
                },
                "taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "keyword": {"type": "string"},
                "sortBy": {"type": "string", "enum": ["NEWEST", "OLDEST"]},
                "page": {
                    "type": "integer",
                    "format": "int32",
                    "default": 1,
                    "description": "页码，从 1 开始",
                    "minimum": 1,
                },
                "size": {
                    "type": "integer",
                    "format": "int32",
                    "default": 20,
                    "description": "每页条数",
                    "maximum": 100,
                    "minimum": 1,
                },
            },
            "required": [],
            "additionalProperties": False,
        },
        invoke=lambda client, args: page_my_applications.asyncio_detailed(
            client=client,
            status=page_my_applications.PageMyApplicationsStatus(args["status"])
            if "status" in args
            else UNSET,
            task_id=args["taskId"] if "taskId" in args else UNSET,
            keyword=args["keyword"] if "keyword" in args else UNSET,
            sort_by=page_my_applications.PageMyApplicationsSortBy(args["sortBy"])
            if "sortBy" in args
            else UNSET,
            page=args["page"] if "page" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "list_task_applications": Operation(
        summary="查询任务接单申请",
        writing=False,
        schema={
            "type": "object",
            "properties": {"taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0}},
            "required": ["taskId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: list_applications.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
        ),
    ),
    "accept_task_directly": Operation(
        summary="直接接单。需要完成校园实名认证",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "termsVersion": {"type": "integer", "format": "int32", "exclusiveMinimum": 0},
            },
            "required": ["taskId", "termsVersion"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: accept_direct.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
            body=accept_direct.TaskVersionRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "taskId",
                    }
                }
            ),
        ),
    ),
    "submit_task_application": Operation(
        summary="提交接单申请。需要完成校园实名认证",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "message": {"type": "string", "maxLength": 300, "minLength": 1},
                "termsVersion": {"type": "integer", "format": "int32", "exclusiveMinimum": 0},
            },
            "required": ["taskId", "message", "termsVersion"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: create_application.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
            body=create_application.CreateTaskApplicationRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "taskId",
                    }
                }
            ),
        ),
    ),
    "withdraw_task_application": Operation(
        summary="撤回本人接单申请",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "applicationId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0}
            },
            "required": ["applicationId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: withdraw_application.asyncio_detailed(
            client=client,
            application_id=args["applicationId"],
        ),
    ),
    "select_task_applicant": Operation(
        summary="选定任务接单者",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "applicationId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "termsVersion": {"type": "integer", "format": "int32", "exclusiveMinimum": 0},
            },
            "required": ["taskId", "applicationId", "termsVersion"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: accept_application.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
            application_id=args["applicationId"],
            body=accept_application.TaskVersionRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "taskId",
                        "applicationId",
                    }
                }
            ),
        ),
    ),
    "extend_task_deadline": Operation(
        summary="延长交付期限",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "deliveryDeadline": {"type": "string", "format": "date-time"},
            },
            "required": ["taskId", "deliveryDeadline"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: extend_task.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
            body=extend_task.ExtendTaskRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "taskId",
                    }
                }
            ),
        ),
    ),
    "submit_completion_proof": Operation(
        summary="提交文字完成凭证",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "description": {"type": "string", "maxLength": 1000, "minLength": 1},
            },
            "required": ["taskId", "description"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: submit_completion_with_images.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
            body=submit_completion_with_images.SubmitCompletionRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "taskId",
                    }
                }
            ),
        ),
    ),
    "confirm_completion": Operation(
        summary="确认履约完成",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "proofId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
            },
            "required": ["taskId", "proofId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: confirm_completion.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
            body=confirm_completion.ConfirmCompletionRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "taskId",
                    }
                }
            ),
        ),
    ),
    "reject_completion": Operation(
        summary="退回完成凭证",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "proofId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "reason": {"type": "string", "maxLength": 300, "minLength": 1},
            },
            "required": ["taskId", "proofId", "reason"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: reject_completion.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
            body=reject_completion.CompletionReasonRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "taskId",
                    }
                }
            ),
        ),
    ),
    "request_task_release": Operation(
        summary="申请解除合作",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "reason": {"type": "string", "maxLength": 300, "minLength": 1},
            },
            "required": ["taskId", "reason"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: propose_negotiation.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
            body=propose_negotiation.ProposeNegotiationRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "taskId",
                    }
                }
            ),
        ),
    ),
    "handle_task_release": Operation(
        summary="同意、拒绝或撤回协商申请",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "negotiationId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "action": {"type": "string", "enum": ["ACCEPT", "REJECT", "WITHDRAW"]},
                "rejectionReason": {"type": ["string", "null"], "maxLength": 300, "minLength": 0},
            },
            "required": ["taskId", "negotiationId", "action"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: handle_negotiation.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
            negotiation_id=args["negotiationId"],
            body=handle_negotiation.HandleNegotiationRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "taskId",
                        "negotiationId",
                    }
                }
            ),
        ),
    ),
    "open_task_dispute": Operation(
        summary="发起履约争议",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "reason": {"type": "string", "maxLength": 500, "minLength": 1},
            },
            "required": ["taskId", "reason"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: open_with_images.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
            body=open_with_images.OpenDisputeRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "taskId",
                    }
                }
            ),
        ),
    ),
    "add_dispute_evidence": Operation(
        summary="提交文字举证",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "id": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "note": {"type": "string", "maxLength": 300, "minLength": 1},
            },
            "required": ["id", "note"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: evidence.asyncio_detailed(
            client=client,
            id=args["id"],
            body=evidence.DisputeEvidenceRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "id",
                    }
                }
            ),
        ),
    ),
    "get_task_reviews": Operation(
        summary="查询任务履约评价",
        writing=False,
        schema={
            "type": "object",
            "properties": {"taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0}},
            "required": ["taskId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: list_reviews.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
        ),
    ),
    "submit_fulfillment_review": Operation(
        summary="提交履约评价",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "taskId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "comment": {"type": ["string", "null"], "maxLength": 500, "minLength": 0},
                "rating": {"type": "integer", "format": "int32", "maximum": 5, "minimum": 1},
            },
            "required": ["taskId", "rating"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: create_review.asyncio_detailed(
            client=client,
            task_id=args["taskId"],
            body=create_review.CreateReviewRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "taskId",
                    }
                }
            ),
        ),
    ),
    "search_community_posts": Operation(
        summary="分页查询公开帖子",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "keyword": {"type": "string"},
                "tag": {"type": "string", "description": "按完整话题标签筛选"},
                "status": {
                    "type": "string",
                    "description": "帖子可见性与状态",
                    "enum": [
                        "PUBLISHED",
                        "PENDING_REVIEW",
                        "HIDDEN",
                        "CLOSED",
                        "DELETED",
                        "REJECTED",
                    ],
                },
                "page": {
                    "type": "integer",
                    "format": "int32",
                    "default": 1,
                    "description": "页码，从 1 开始",
                    "minimum": 1,
                },
                "size": {
                    "type": "integer",
                    "format": "int32",
                    "default": 20,
                    "description": "每页条数",
                    "maximum": 100,
                    "minimum": 1,
                },
            },
            "required": [],
            "additionalProperties": False,
        },
        invoke=lambda client, args: list_posts.asyncio_detailed(
            client=client,
            keyword=args["keyword"] if "keyword" in args else UNSET,
            tag=args["tag"] if "tag" in args else UNSET,
            status=list_posts.ListPostsStatus(args["status"]) if "status" in args else UNSET,
            page=args["page"] if "page" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "get_post_detail": Operation(
        summary="读取帖子详情",
        writing=False,
        schema={
            "type": "object",
            "properties": {"postId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0}},
            "required": ["postId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: get_post_detail.asyncio_detailed(
            client=client,
            post_id=args["postId"],
        ),
    ),
    "locate_post_reply": Operation(
        summary="定位公开讨论中的一级回复与楼内回复。返回一级回复编号 rootId 和从 0 开始的偏移量 rootOffset、childOffset。正文见对应的回复列表",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "postId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "replyId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
            },
            "required": ["postId", "replyId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: locate_reply.asyncio_detailed(
            client=client,
            post_id=args["postId"],
            reply_id=args["replyId"],
        ),
    ),
    "list_post_replies": Operation(
        summary="分页读取帖子回复",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "postId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "page": {
                    "type": "integer",
                    "format": "int32",
                    "default": 1,
                    "description": "页码，从 1 开始",
                    "minimum": 1,
                },
                "size": {
                    "type": "integer",
                    "format": "int32",
                    "default": 20,
                    "description": "每页条数",
                    "maximum": 100,
                    "minimum": 1,
                },
            },
            "required": ["postId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: list_replies.asyncio_detailed(
            client=client,
            post_id=args["postId"],
            page=args["page"] if "page" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "list_reply_children": Operation(
        summary="分页读取楼中楼回复",
        writing=False,
        schema={
            "type": "object",
            "properties": {
                "postId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "rootReplyId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "page": {
                    "type": "integer",
                    "format": "int32",
                    "default": 1,
                    "description": "页码，从 1 开始",
                    "minimum": 1,
                },
                "size": {
                    "type": "integer",
                    "format": "int32",
                    "default": 20,
                    "description": "每页条数",
                    "maximum": 100,
                    "minimum": 1,
                },
            },
            "required": ["postId", "rootReplyId"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: list_children.asyncio_detailed(
            client=client,
            post_id=args["postId"],
            root_reply_id=args["rootReplyId"],
            page=args["page"] if "page" in args else UNSET,
            size=args["size"] if "size" in args else UNSET,
        ),
    ),
    "publish_community_post": Operation(
        summary="发布纯文字帖子",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "content": {"type": "string", "maxLength": 5000, "minLength": 1},
                "tags": {
                    "type": ["array", "null"],
                    "description": "话题标签，去除首尾空白并去重",
                    "items": {"type": "string", "maxLength": 20, "minLength": 1},
                    "maxItems": 5,
                    "minItems": 0,
                },
                "title": {"type": "string", "maxLength": 100, "minLength": 1},
            },
            "required": ["content", "title"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: create_post_with_images.asyncio_detailed(
            client=client,
            body=create_post_with_images.CreatePostRequest.from_dict(args),
        ),
    ),
    "reply_to_post": Operation(
        summary="提交帖子回复。回复具体评论时，parentReplyId 填该评论的 replyId",
        writing=True,
        schema={
            "type": "object",
            "properties": {
                "postId": {"type": "integer", "format": "int64", "exclusiveMinimum": 0},
                "content": {"type": "string", "maxLength": 2000, "minLength": 1},
                "parentReplyId": {
                    "type": ["integer", "null"],
                    "format": "int64",
                    "exclusiveMinimum": 0,
                },
            },
            "required": ["postId", "content"],
            "additionalProperties": False,
        },
        invoke=lambda client, args: create_reply.asyncio_detailed(
            client=client,
            post_id=args["postId"],
            body=create_reply.CreateReplyRequest.from_dict(
                {
                    key: value
                    for key, value in args.items()
                    if key
                    not in {
                        "postId",
                    }
                }
            ),
        ),
    ),
}
