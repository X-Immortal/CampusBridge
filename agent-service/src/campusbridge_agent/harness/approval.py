import logging
from collections.abc import Awaitable, Callable
from datetime import UTC, datetime
from time import perf_counter
from typing import Any

from langchain.agents.middleware import HumanInTheLoopMiddleware
from langchain_core.messages import ToolMessage
from langgraph.prebuilt.tool_node import ToolCallRequest
from langgraph.types import Command, Interrupt
from pydantic import BaseModel, ValidationError
from pydantic.alias_generators import to_camel

from campusbridge_agent.clients.business_api import BusinessApiError, WriteNotSent
from campusbridge_agent.errors import UNCERTAIN_WRITE_NOTICE, AgentErrorCode
from campusbridge_agent.harness.state import (
    ApprovalDecision,
    ApprovalDetail,
    CampusBridgeAgentState,
)
from campusbridge_agent.memory.settings import AccountSettings
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import JsonObject
from campusbridge_agent.tools.common import result_message
from campusbridge_agent.tools.registry import ToolRegistry

logger = logging.getLogger(__name__)

# Titles and consequences shown by the trusted client, indexed by the gated tool.
CONFIRMATIONS = {
    "delete_task_draft": ("删除草稿", "草稿将从个人草稿箱移除。"),
    "publish_task": ("发布任务", "提交后按内容检查结果公开或送审。"),
    "edit_task": ("编辑招募中的任务", "修改后重新检查内容，可能转为待审核。"),
    "cancel_task": ("取消任务", "结束审核或招募，现有申请失效，已托管的积分退回发布者。"),
    "accept_task_directly": ("直接接单", "接单后须按约定交付。"),
    "submit_task_application": ("提交接单申请", "发布者会收到申请留言。"),
    "withdraw_task_application": ("撤回接单申请", "撤回后发布者无法选定该申请。"),
    "select_task_applicant": ("选定任务申请者", "选定后进入履约，其余待处理申请自动拒绝。"),
    "extend_task_deadline": ("延长交付期限", "任务改用新的交付期限。"),
    "submit_completion_proof": ("提交完成凭证", "提交后由发布者确认或退回。"),
    "handle_completion_proof": ("确认完成凭证", "任务完成，已托管的积分结算给接单者。"),
    "request_task_release": ("申请解除任务", "对方同意后解除任务，等待答复期间仍需按时交付。"),
    "handle_task_release": ("同意解除任务", "任务取消，已托管的积分退回发布者。"),
    "manage_task_dispute": ("发起履约争议", "发起争议后暂停自动确认与结算。"),
    "submit_fulfillment_review": ("提交履约评价", "评价提交后公开，无法修改或删除。"),
    "publish_community_post": ("发布社区帖子", "提交后按内容检查结果公开或送审。"),
}


def approval_detail(item: Interrupt) -> ApprovalDetail:
    """Render exactly the arguments held by LangGraph for this pending call."""
    value = item.value
    name = value["name"]
    args = value["args"]
    summary: JsonObject = {to_camel(k): v for k, v in args.items() if k != "fields"}
    if fields := args.get("fields"):
        summary.update({to_camel(k): v for k, v in fields.items()})
    title, effect = CONFIRMATIONS[name]
    if name == "publish_task":
        if summary.get("rewardType") == "ONLINE":
            effect += f"线上报酬将冻结 {summary.get('rewardAmount')} 积分。"
        if "draftId" in summary:
            effect += "发布成功后移除原草稿。"
    elif name == "handle_completion_proof" and args["action"] == "reject":
        title, effect = "退回完成凭证", "退回后由接单者补交凭证。"
    elif name == "handle_task_release" and args["action"] != "ACCEPT":
        title = "拒绝解除任务" if args["action"] == "REJECT" else "撤回解除申请"
        effect = "任务继续履行，交付期限不变。"
    elif name == "manage_task_dispute" and args["mode"] == "add_evidence":
        title, effect = "补充争议举证", "补充说明将写入争议记录。"
    elif name == "publish_community_post" and args["mode"] == "reply":
        title, effect = "回复社区帖子", "回复将公开展示。"
    return ApprovalDetail(
        approval_id=f"appr_{item.id}",
        tool_call_id=value["tool_call_id"],
        action_name=name,
        action_title=title,
        summary=summary,
        risk_summary=effect,
    )


def business_error(call_id: str, exc: BusinessApiError, *, writing: bool) -> ToolMessage:
    payload: JsonObject = {
        "code": str(exc.code),
        "message": exc.message,
        "errors": [{"field": i["field"], "message": i["message"]} for i in exc.errors],
    }
    if writing and exc.http_status >= 500 and not isinstance(exc, WriteNotSent):
        payload.update(outcome="unknown", message=f"{exc.message}。{UNCERTAIN_WRITE_NOTICE}")
    return result_message(call_id, payload, status="error")


class BusinessTools(HumanInTheLoopMiddleware[CampusBridgeAgentState, AgentRuntimeContext, Any]):
    def __init__(self, registry: ToolRegistry, accounts: AccountSettings) -> None:
        self.registry = registry
        self.accounts = accounts
        super().__init__(
            interrupt_on={
                name: {"allowed_decisions": ["approve", "reject"], "description": title}
                for name, (title, _) in CONFIRMATIONS.items()
            },
            interrupt_mode="per_call",
        )

    async def awrap_tool_call(
        self,
        request: ToolCallRequest,
        handler: Callable[[ToolCallRequest], Awaitable[ToolMessage | Command[Any]]],
    ) -> ToolMessage | Command[Any]:
        call = request.tool_call
        name, call_id = call["name"], call["id"]
        if name not in self.registry.tools:
            return await handler(request)
        context = request.runtime.context
        assert isinstance(context, AgentRuntimeContext) and call_id is not None
        pending = context.run.approvals.get(call_id)
        started = perf_counter()
        try:
            self.registry.check_access(name, context)
            if pending or (
                name in self.interrupt_on
                and (await self.accounts.get(context.user_id)).confirm_important_actions
            ):
                schema = self.registry.tools[name].tool_call_schema
                assert isinstance(schema, type) and issubclass(schema, BaseModel)
                schema.model_validate(call["args"])
                result = await super().awrap_tool_call(request, handler)
            else:
                result = await handler(request)
            assert isinstance(result, ToolMessage)
        except BusinessApiError as exc:
            result = business_error(
                call_id, exc, writing=name in self.interrupt_on or name == "save_task_draft"
            )
        except ValidationError as exc:
            result = result_message(
                call_id,
                {
                    "code": AgentErrorCode.VALIDATION_FAILED,
                    "message": "工具参数不符合约束",
                    "errors": [
                        {"field": ".".join(map(str, e["loc"])), "message": e["msg"]}
                        for e in exc.errors()
                    ],
                },
                status="error",
            )
        if pending:
            decision = context.run.decision
            if decision == ApprovalDecision.REJECT:
                result = result_message(
                    call_id, {"code": "REJECTED", "message": "用户拒绝了本次操作"}, status="error"
                )
            result.response_metadata.update(
                approval=pending.model_dump(by_alias=True), decision=decision
            )
        result.name = name
        result.response_metadata["createdAt"] = datetime.now(UTC).isoformat()
        logger.info(
            "Business tool trace_id=%s name=%s call_id=%s decision=%s status=%s duration_ms=%.1f",
            context.trace_id,
            name,
            call_id,
            context.run.decision if pending else None,
            result.status,
            (perf_counter() - started) * 1000,
        )
        return result
