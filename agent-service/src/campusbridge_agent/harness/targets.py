"""Resolve display names for approval targets with the caller's business permissions."""

from typing import Annotated, Literal

from pydantic import Field

from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError
from campusbridge_agent.clients.generated.api.community import get_post_detail
from campusbridge_agent.clients.generated.api.task_applications import list_applications
from campusbridge_agent.clients.generated.api.tasks import get_task_detail, get_task_draft
from campusbridge_agent.clients.generated.models import (
    PostDetailView,
    TaskDetailView,
    TaskDraftView,
)
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import ApiModel, JsonObject, PositiveId


class TaskTarget(ApiModel):
    type: Literal["task"]
    task_id: PositiveId
    label: str


class DraftTarget(ApiModel):
    type: Literal["draft"]
    draft_id: PositiveId
    label: str


class PostTarget(ApiModel):
    type: Literal["post"]
    post_id: PositiveId
    label: str


class ReplyTarget(ApiModel):
    type: Literal["reply"]
    post_id: PositiveId
    reply_id: PositiveId
    label: str


class ApplicationTarget(ApiModel):
    type: Literal["application"]
    task_id: PositiveId
    application_id: PositiveId
    label: str


class ProofTarget(ApiModel):
    type: Literal["proof"]
    task_id: PositiveId
    proof_id: PositiveId
    label: str


class NegotiationTarget(ApiModel):
    type: Literal["negotiation"]
    task_id: PositiveId
    negotiation_id: PositiveId
    label: str


type ApprovalTarget = Annotated[
    TaskTarget
    | DraftTarget
    | PostTarget
    | ReplyTarget
    | ApplicationTarget
    | ProofTarget
    | NegotiationTarget,
    Field(discriminator="type"),
]


def _id(args: JsonObject, key: str) -> int | None:
    value = args.get(key)
    # JSON Schema also accepts integer-valued floats in tool calls.
    if isinstance(value, (int, float)) and 0 < value <= 2**53 - 1 and int(value) == value:
        return int(value)
    return None


async def approval_target(
    business: BusinessApi, context: AgentRuntimeContext, args: JsonObject
) -> ApprovalTarget | None:
    client = business.client
    task_id = _id(args, "taskId")
    draft_id = _id(args, "draftId")
    post_id = _id(args, "postId")
    application_id = _id(args, "applicationId")
    label = ""
    try:
        if task_id and application_id:
            candidates = await business.call(
                context, list_applications.asyncio_detailed(task_id, client=client)
            )
            if isinstance(candidates, list):
                label = next(
                    (c.nickname or "" for c in candidates if c.application_id == application_id), ""
                )
        elif task_id:
            task = await business.call(
                context, get_task_detail.asyncio_detailed(task_id, client=client)
            )
            if isinstance(task, TaskDetailView) and task.id == task_id:
                label = task.title
        elif draft_id:
            draft = await business.call(
                context, get_task_draft.asyncio_detailed(draft_id, client=client)
            )
            if isinstance(draft, TaskDraftView) and draft.id == draft_id:
                label = draft.title or ""
        elif post_id:
            detail = await business.call(
                context, get_post_detail.asyncio_detailed(post_id, client=client)
            )
            if isinstance(detail, PostDetailView) and detail.post.id == post_id:
                label = detail.post.title
    except BusinessApiError as exc:
        if exc.http_status == 401:
            raise

    label = " ".join(label.split())
    if task_id:
        if application_id:
            return ApplicationTarget(
                type="application",
                task_id=task_id,
                application_id=application_id,
                label=f"{label} · 申请 #{application_id}"
                if label
                else f"接单申请 #{application_id}",
            )
        label = label or f"任务 #{task_id}"
        if proof_id := _id(args, "proofId"):
            return ProofTarget(
                type="proof",
                task_id=task_id,
                proof_id=proof_id,
                label=f"{label} · 凭证 #{proof_id}",
            )
        if negotiation_id := _id(args, "negotiationId"):
            return NegotiationTarget(
                type="negotiation",
                task_id=task_id,
                negotiation_id=negotiation_id,
                label=f"{label} · 解除申请 #{negotiation_id}",
            )
        return TaskTarget(type="task", task_id=task_id, label=label)
    if draft_id:
        return DraftTarget(type="draft", draft_id=draft_id, label=label or f"任务草稿 #{draft_id}")
    if post_id:
        label = label or f"帖子 #{post_id}"
        if reply_id := _id(args, "parentReplyId"):
            return ReplyTarget(
                type="reply",
                post_id=post_id,
                reply_id=reply_id,
                label=f"{label} · 回复 #{reply_id}",
            )
        return PostTarget(type="post", post_id=post_id, label=label)
    return None
