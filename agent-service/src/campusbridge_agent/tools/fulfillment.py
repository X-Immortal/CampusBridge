from enum import StrEnum
from typing import Annotated

from langchain.tools import tool
from langchain_core.messages import ToolMessage
from pydantic import Field

from campusbridge_agent.clients.business_api import BusinessApi, or_else
from campusbridge_agent.clients.generated.api.disputes import evidence, open_with_images
from campusbridge_agent.clients.generated.api.reviews import create_review
from campusbridge_agent.clients.generated.api.tasks import (
    confirm_completion,
    list_my_tasks,
    reject_completion,
    submit_completion_with_images,
)
from campusbridge_agent.clients.generated.models.completion_reason_request import (
    CompletionReasonRequest,
)
from campusbridge_agent.clients.generated.models.confirm_completion_request import (
    ConfirmCompletionRequest,
)
from campusbridge_agent.clients.generated.models.create_review_request import CreateReviewRequest
from campusbridge_agent.clients.generated.models.dispute_evidence_request import (
    DisputeEvidenceRequest,
)
from campusbridge_agent.clients.generated.models.list_my_tasks_role import ListMyTasksRole
from campusbridge_agent.clients.generated.models.list_my_tasks_status import ListMyTasksStatus
from campusbridge_agent.clients.generated.models.open_dispute_request import OpenDisputeRequest
from campusbridge_agent.clients.generated.models.submit_completion_request import (
    SubmitCompletionRequest,
)
from campusbridge_agent.clients.generated.types import UNSET
from campusbridge_agent.clients.tasks import load_task
from campusbridge_agent.clients.views import FulfillmentSummary, ProofSummary, TaskDetails
from campusbridge_agent.schemas import Page, PositiveId, Reason, Size
from campusbridge_agent.tools.common import (
    BusinessRuntime,
    BusinessTool,
    invalid,
    json_fields,
    paged,
    task_page,
    tool_result,
)


class CompletionAction(StrEnum):
    CONFIRM = "confirm"
    REJECT = "reject"


class DisputeMode(StrEnum):
    OPEN = "open"
    ADD_EVIDENCE = "add_evidence"


def fulfillment_tools(business: BusinessApi) -> list[BusinessTool]:
    call = business.call

    @tool
    async def list_my_fulfillments(
        runtime: BusinessRuntime,
        role: ListMyTasksRole | None = None,
        status: ListMyTasksStatus = ListMyTasksStatus.IN_PROGRESS,
        page: Page = 1,
        size: Size = 5,
    ) -> ToolMessage:
        """按本人角色和任务状态查询履约进度，默认查看执行中的任务。"""
        response = await call(
            runtime.context,
            list_my_tasks.asyncio_detailed(
                client=business.client, role=role or UNSET, status=status, page=page, size=size
            ),
        )
        return tool_result(runtime, paged(response, FulfillmentSummary.project, size=size))

    @tool
    async def get_fulfillment_detail(
        task_id: PositiveId,
        runtime: BusinessRuntime,
    ) -> ToolMessage:
        """按任务编号查询交付记录、退回说明及争议状态。"""
        task = await load_task(business, runtime.context, task_id)
        return tool_result(
            runtime,
            {
                **TaskDetails.project(task),
                "submissions": [
                    ProofSummary.from_submission(item) for item in or_else(task.submissions, [])
                ],
                "dispute": json_fields(
                    id=task.dispute.id,
                    status=task.dispute.status,
                    ruling=task.dispute.ruling,
                )
                if task.dispute
                else {},
                "negotiations": [
                    json_fields(
                        id=item.id,
                        status=item.status,
                        initiator_id=item.initiator_id,
                        expires_at=item.expires_at,
                        reason=item.reason,
                        rejection_reason=item.rejection_reason,
                        expiry_reason=item.expiry_reason,
                        handled_at=item.handled_at,
                    )
                    for item in or_else(task.negotiations, [])
                ],
            },
        )

    @tool
    async def list_task_deadline_changes(
        task_id: PositiveId,
        runtime: BusinessRuntime,
        page: Page = 1,
        size: Size = 5,
    ) -> ToolMessage:
        """按任务分页查看延期与补交造成的期限变化。"""
        task = await load_task(business, runtime.context, task_id)
        changes = [
            row for row in or_else(task.history, []) if row.original_deadline and row.new_deadline
        ]
        return tool_result(
            runtime,
            task_page(
                task_id,
                changes,
                page,
                size,
                lambda row: json_fields(
                    event_type=row.event_type,
                    original_deadline=row.original_deadline,
                    new_deadline=row.new_deadline,
                    note=row.note,
                    created_at=row.created_at,
                    operator_id=row.operator_id,
                ),
            ),
        )

    @tool
    async def submit_completion_proof(
        task_id: PositiveId,
        description: Annotated[str, Field(min_length=1, max_length=1000, pattern=r"\S")],
        runtime: BusinessRuntime,
    ) -> ToolMessage:
        """提交纯文字完成凭证，带图请从原生页面上传。"""
        result = await call(
            runtime.context,
            submit_completion_with_images.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                body=SubmitCompletionRequest(description=description),
            ),
        )
        return tool_result(runtime, ProofSummary.project(result))

    @tool
    async def handle_completion_proof(
        task_id: PositiveId,
        proof_id: PositiveId,
        action: CompletionAction,
        runtime: BusinessRuntime,
        reason: Reason | None = None,
    ) -> ToolMessage:
        """确认完成或带说明驳回凭证。"""
        if action == CompletionAction.CONFIRM and reason is not None:
            raise invalid("仅退回凭证时可填写原因")
        if action == CompletionAction.CONFIRM:
            await call(
                runtime.context,
                confirm_completion.asyncio_detailed(
                    client=business.client,
                    task_id=task_id,
                    body=ConfirmCompletionRequest(proof_id=proof_id),
                ),
                optional=True,
            )
        else:
            if not reason:
                raise invalid("退回凭证须填写原因")
            await call(
                runtime.context,
                reject_completion.asyncio_detailed(
                    client=business.client,
                    task_id=task_id,
                    body=CompletionReasonRequest(proof_id=proof_id, reason=reason),
                ),
                optional=True,
            )
        return tool_result(runtime, {"taskId": task_id, "proofId": proof_id, "action": action})

    @tool
    async def manage_task_dispute(
        mode: DisputeMode,
        text: Annotated[str, Field(min_length=1, max_length=500, pattern=r"\S")],
        runtime: BusinessRuntime,
        task_id: PositiveId | None = None,
        dispute_id: PositiveId | None = None,
    ) -> ToolMessage:
        """发起履约争议或补充文字举证。"""
        if mode == DisputeMode.OPEN:
            if task_id is None or dispute_id is not None:
                raise invalid("发起争议须指定任务编号")
            result = await call(
                runtime.context,
                open_with_images.asyncio_detailed(
                    client=business.client, task_id=task_id, body=OpenDisputeRequest(reason=text)
                ),
            )
            data = json_fields(
                id=result.id,
                task_id=result.task_id,
                status=result.status,
            )
        else:
            if dispute_id is None or task_id is not None:
                raise invalid("补充举证须指定争议编号")
            await call(
                runtime.context,
                evidence.asyncio_detailed(
                    client=business.client, id=dispute_id, body=DisputeEvidenceRequest(note=text)
                ),
                optional=True,
            )
            data = {"id": dispute_id, "evidenceAdded": True}
        return tool_result(runtime, data)

    @tool
    async def submit_fulfillment_review(
        task_id: PositiveId,
        rating: Annotated[int, Field(ge=1, le=5, strict=True)],
        runtime: BusinessRuntime,
        comment: Annotated[str, Field(max_length=500)] | None = None,
    ) -> ToolMessage:
        """提交履约互评。1 至 2 星须填写评语。"""
        result = await call(
            runtime.context,
            create_review.asyncio_detailed(
                client=business.client,
                task_id=task_id,
                body=CreateReviewRequest(rating=rating, comment=comment or UNSET),
            ),
        )
        return tool_result(
            runtime,
            json_fields(
                id=result.id,
                task_id=result.task_id,
                rating=result.rating,
            ),
        )

    return [
        BusinessTool(list_my_fulfillments),
        BusinessTool(get_fulfillment_detail),
        BusinessTool(list_task_deadline_changes),
        BusinessTool(submit_completion_proof),
        BusinessTool(handle_completion_proof),
        BusinessTool(manage_task_dispute),
        BusinessTool(submit_fulfillment_review),
    ]
