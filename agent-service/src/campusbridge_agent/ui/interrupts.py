from dataclasses import dataclass

from ag_ui.core import Interrupt as UiInterrupt
from langgraph.types import Interrupt, StateSnapshot
from pydantic import Field

from campusbridge_agent.harness.state import (
    ApprovalDecision,
    ApprovalDetail,
    ApprovalReply,
    InterruptReason,
)
from campusbridge_agent.schemas import ApiModel, JsonObject
from campusbridge_agent.tools.catalog import CONFIRMATIONS
from campusbridge_agent.ui.questions import QuestionCard


class PendingInterrupt(ApiModel):
    interrupt_id: str
    run_id: str | None = Field(default=None, exclude_if=lambda value: value is None)
    reason: InterruptReason
    message: str
    question: QuestionCard | None = Field(default=None, exclude_if=lambda value: value is None)
    approval_id: str | None = Field(default=None, exclude_if=lambda value: value is None)
    approval: ApprovalDetail | None = Field(default=None, exclude_if=lambda value: value is None)


def approval_detail(item: Interrupt) -> ApprovalDetail:
    """Render exactly the arguments held by LangGraph for this pending call."""
    value = item.value
    name = value["name"]
    summary: JsonObject = value["args"]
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
        approval_id=f"appr_{item.id}",
        tool_call_id=value["tool_call_id"],
        action_name=name,
        action_title=title,
        summary=summary,
        risk_summary=effect,
    )


def describe_interrupt(raw: Interrupt) -> PendingInterrupt:
    value = raw.value
    if value["type"] == InterruptReason.ASK_USER:
        return PendingInterrupt(
            interrupt_id=raw.id,
            reason=InterruptReason.ASK_USER,
            run_id=value["runId"],
            message=value["question"]["questions"][0]["prompt"],
            question=QuestionCard.model_validate(value["question"]),
        )
    approval = approval_detail(raw)
    return PendingInterrupt(
        interrupt_id=raw.id,
        reason=InterruptReason.TOOL_APPROVAL,
        message=approval.action_title,
        approval_id=approval.approval_id,
        approval=approval,
    )


@dataclass(frozen=True)
class Interrupts:
    interrupts: dict[str, PendingInterrupt]

    @classmethod
    def from_checkpoint(cls, snapshot: StateSnapshot) -> "Interrupts":
        interrupts = {}
        for raw in snapshot.interrupts:
            info = describe_interrupt(raw)
            interrupts[raw.id] = info
        return cls(interrupts)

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
            schema = ApprovalReply.model_json_schema()
            schema["properties"]["approvalId"]["const"] = info.approval_id
            item.response_schema = schema
