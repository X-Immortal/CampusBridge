from ag_ui.core import Interrupt as UiInterrupt
from langgraph.types import Interrupt
from pydantic import Field

from campusbridge_agent.harness.approval import approval_detail
from campusbridge_agent.harness.state import (
    ApprovalDecision,
    ApprovalDetail,
    ApprovalReply,
    InterruptReason,
)
from campusbridge_agent.schemas import ApiModel
from campusbridge_agent.ui.questions import QuestionCard


class PendingInterrupt(ApiModel):
    interrupt_id: str
    reason: InterruptReason
    message: str
    question: QuestionCard | None = Field(default=None, exclude_if=lambda value: value is None)
    approval: ApprovalDetail | None = Field(default=None, exclude_if=lambda value: value is None)


def describe_interrupt(raw: Interrupt) -> PendingInterrupt:
    value = raw.value
    if value["type"] == InterruptReason.ASK_USER:
        question = QuestionCard.model_validate(value["response_metadata"]["question"])
        return PendingInterrupt(
            interrupt_id=raw.id,
            reason=InterruptReason.ASK_USER,
            message=question.questions[0].prompt,
            question=question,
        )
    approval = approval_detail(value["tool_call_id"], value["name"], value["args"])
    return PendingInterrupt(
        interrupt_id=raw.id,
        reason=InterruptReason.TOOL_APPROVAL,
        message=approval.action_title,
        approval=approval,
    )


def stream_interrupt(raw: Interrupt) -> UiInterrupt:
    info = describe_interrupt(raw)
    item = UiInterrupt(id=raw.id, reason=info.reason, message=info.message)
    if info.question:
        item.metadata = info.question.model_dump(by_alias=True)
    elif info.approval:
        item.tool_call_id = info.approval.tool_call_id
        item.metadata = {
            **info.approval.model_dump(mode="json", by_alias=True),
            "allowedDecisions": list(ApprovalDecision),
        }
        item.response_schema = ApprovalReply.model_json_schema()
    return item
