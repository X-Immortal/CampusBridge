from dataclasses import dataclass

from ag_ui.core import Interrupt as UiInterrupt
from langgraph.types import Interrupt, StateSnapshot
from pydantic import Field

from campusbridge_agent.harness.state import (
    ApprovalDecision,
    ApprovalDetail,
    ApprovalReply,
    InterruptReason,
    interrupted_run_id,
)
from campusbridge_agent.schemas import ApiModel, JsonObject
from campusbridge_agent.tools.catalog import CONFIRMATIONS
from campusbridge_agent.ui.questions import QuestionCard


class PendingInterrupt(ApiModel):
    interrupt_id: str
    run_id: str
    reason: InterruptReason
    message: str
    question: QuestionCard | None = Field(default=None, exclude_if=lambda value: value is None)
    approval: ApprovalDetail | None = Field(default=None, exclude_if=lambda value: value is None)


def approval_detail(call_id: str, name: str, summary: JsonObject) -> ApprovalDetail:
    """Describe the same tool call in the pending panel and the timeline."""
    title, effect = CONFIRMATIONS[name]
    if name in {"publish_task", "publish_task_draft"} and summary.get("rewardType") == "ONLINE":
        amount = summary.get("rewardAmount")
        effect += (
            f"线上报酬将冻结 {amount} 积分。"
            if amount is not None
            else "线上报酬按金额冻结等额积分。"
        )
    elif name == "handle_task_release" and summary["action"] != "ACCEPT":
        title = "拒绝解除任务" if summary["action"] == "REJECT" else "撤回解除申请"
        effect = "任务继续履行，交付期限不变。"
    return ApprovalDetail(
        tool_call_id=call_id,
        action_name=name,
        action_title=title,
        summary=summary,
        risk_summary=effect,
    )


def describe_interrupt(raw: Interrupt, run_id: str) -> PendingInterrupt:
    value = raw.value
    if value["type"] == InterruptReason.ASK_USER:
        question = QuestionCard.model_validate(value["response_metadata"]["question"])
        return PendingInterrupt(
            interrupt_id=raw.id,
            reason=InterruptReason.ASK_USER,
            run_id=run_id,
            message=question.questions[0].prompt,
            question=question,
        )
    approval = approval_detail(value["tool_call_id"], value["name"], value["args"])
    return PendingInterrupt(
        interrupt_id=raw.id,
        reason=InterruptReason.TOOL_APPROVAL,
        run_id=run_id,
        message=approval.action_title,
        approval=approval,
    )


@dataclass(frozen=True)
class Interrupts:
    interrupts: dict[str, PendingInterrupt]

    @classmethod
    def from_checkpoint(cls, snapshot: StateSnapshot) -> "Interrupts":
        run_id = interrupted_run_id(snapshot)
        if not run_id:
            return cls({})
        return cls({raw.id: describe_interrupt(raw, run_id) for raw in snapshot.interrupts})

    def describe_outcome(self, items: list[UiInterrupt]) -> None:
        for item in items:
            info = self.interrupts[item.id]
            item.reason = info.reason
            item.message = info.message
            if not info.approval:
                assert info.question
                item.metadata = info.question.model_dump(by_alias=True)
                item.response_schema = None
                continue
            item.tool_call_id = info.approval.tool_call_id
            item.metadata = {
                **info.approval.model_dump(by_alias=True),
                "allowedDecisions": list(ApprovalDecision),
            }
            item.response_schema = ApprovalReply.model_json_schema()
