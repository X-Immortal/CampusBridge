from dataclasses import dataclass

from ag_ui.core import Interrupt as UiInterrupt
from langgraph.types import Interrupt, StateSnapshot
from pydantic import Field

from campusbridge_agent.harness.state import (
    ApprovalDecision,
    ApprovalDetail,
    ApprovalReply,
    InterruptReason,
    SurfaceMap,
)
from campusbridge_agent.schemas import ApiModel, PendingApproval
from campusbridge_agent.ui.questions import QuestionCard


class PendingInterrupt(ApiModel):
    interrupt_id: str
    run_id: str | None = Field(default=None, exclude_if=lambda value: value is None)
    reason: InterruptReason
    message: str
    question: QuestionCard | None = Field(default=None, exclude_if=lambda value: value is None)
    approval_id: str | None = Field(default=None, exclude_if=lambda value: value is None)
    approval: ApprovalDetail | None = Field(default=None, exclude_if=lambda value: value is None)


def describe_interrupt(raw: Interrupt, proposals: dict[str, PendingApproval]) -> PendingInterrupt:
    value = raw.value
    if value["type"] == InterruptReason.ASK_USER:
        return PendingInterrupt(
            interrupt_id=raw.id,
            reason=InterruptReason.ASK_USER,
            run_id=value["runId"],
            message=value["question"]["questions"][0]["prompt"],
            question=QuestionCard.model_validate(value["question"]),
        )
    pending = proposals[value["tool_call_id"]]
    reason = InterruptReason.TOOL_APPROVAL
    message = pending["action_title"]
    if value["type"] in (
        InterruptReason.AUTHENTICATION_REQUIRED.lower(),
        InterruptReason.CONNECTION_RETRY.lower(),
    ):
        reason = InterruptReason(value["type"].upper())
        message = value["message"]
    return PendingInterrupt(
        interrupt_id=raw.id,
        reason=reason,
        message=message,
        approval_id=pending["approval_id"],
        approval=ApprovalDetail.model_validate(pending),
    )


@dataclass(frozen=True)
class SurfaceState:
    operations: SurfaceMap
    interrupts: dict[str, PendingInterrupt]

    @classmethod
    def from_checkpoint(cls, snapshot: StateSnapshot) -> "SurfaceState":
        operations = dict(snapshot.values.get("ui_surfaces", {}))
        interrupts = {}
        for raw in snapshot.interrupts:
            info = describe_interrupt(raw, snapshot.values.get("prepared_writes", {}))
            interrupts[raw.id] = info
        return cls(operations, interrupts)

    @property
    def approval(self) -> ApprovalDetail | None:
        return next((item.approval for item in self.interrupts.values() if item.approval), None)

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
