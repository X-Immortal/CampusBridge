"""Resolve display names for approval targets with the caller's business permissions."""

from typing import Annotated, Literal
from uuid import UUID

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
from campusbridge_agent.schemas import ApiModel, JsonObject


class TaskTarget(ApiModel):
    type: Literal["task"]
    task_id: UUID
    label: str


class DraftTarget(ApiModel):
    type: Literal["draft"]
    draft_id: UUID
    label: str


class PostTarget(ApiModel):
    type: Literal["post"]
    post_id: UUID
    label: str


class ReplyTarget(ApiModel):
    type: Literal["reply"]
    post_id: UUID
    reply_id: UUID
    label: str


class ApplicationTarget(ApiModel):
    type: Literal["application"]
    task_id: UUID
    application_id: UUID
    label: str


class ProofTarget(ApiModel):
    type: Literal["proof"]
    task_id: UUID
    proof_id: UUID
    label: str


class NegotiationTarget(ApiModel):
    type: Literal["negotiation"]
    task_id: UUID
    negotiation_id: UUID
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


def _id(args: JsonObject, key: str) -> UUID | None:
    value = args.get(key)
    if isinstance(value, str):
        try:
            return UUID(value)
        except ValueError:
            return None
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
                label=f"{label} · 申请" if label else "接单申请",
            )
        label = label or "任务"
        if proof_id := _id(args, "proofId"):
            return ProofTarget(
                type="proof",
                task_id=task_id,
                proof_id=proof_id,
                label=f"{label} · 凭证",
            )
        if negotiation_id := _id(args, "negotiationId"):
            return NegotiationTarget(
                type="negotiation",
                task_id=task_id,
                negotiation_id=negotiation_id,
                label=f"{label} · 解除申请",
            )
        return TaskTarget(type="task", task_id=task_id, label=label)
    if draft_id:
        return DraftTarget(type="draft", draft_id=draft_id, label=label or "任务草稿")
    if post_id:
        label = label or "帖子"
        if reply_id := _id(args, "parentReplyId"):
            return ReplyTarget(
                type="reply",
                post_id=post_id,
                reply_id=reply_id,
                label=f"{label} · 回复",
            )
        return PostTarget(type="post", post_id=post_id, label=label)
    return None
