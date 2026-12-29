from dataclasses import dataclass

from langchain_core.tools import BaseTool
from pydantic import BaseModel

from campusbridge_agent.clients.business_api import BusinessApi
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.tools.common import require_verified
from campusbridge_agent.tools.community import community_tools
from campusbridge_agent.tools.drafts import draft_tools
from campusbridge_agent.tools.fulfillment import fulfillment_tools
from campusbridge_agent.tools.matching import matching_tools
from campusbridge_agent.tools.negotiations import negotiation_tools
from campusbridge_agent.tools.overview import overview_tools
from campusbridge_agent.tools.tasks import task_tools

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
WRITE_TOOLS = frozenset(CONFIRMATIONS) | {"save_task_draft"}


def strict_inputs(tool: BaseTool) -> BaseTool:
    # LangChain derives separate Pydantic models for execution and model-visible arguments.
    for schema in (tool.get_input_schema(), tool.tool_call_schema):
        if not isinstance(schema, type) or not issubclass(schema, BaseModel):
            raise TypeError(f"{tool.name} requires a Pydantic input schema")
        if schema.model_config.get("extra") != "forbid":
            schema.model_config["extra"] = "forbid"
            schema.model_rebuild(force=True)
    return tool


@dataclass(frozen=True)
class ToolRegistry:
    tools: dict[str, BaseTool]
    verified_only: frozenset[str]

    @classmethod
    def build(cls, business: BusinessApi) -> "ToolRegistry":
        entries = [
            *overview_tools(business),
            *draft_tools(business),
            *task_tools(business),
            *matching_tools(business),
            *fulfillment_tools(business),
            *negotiation_tools(business),
            *community_tools(business),
        ]
        return cls(
            tools={entry.tool.name: strict_inputs(entry.tool) for entry in entries},
            verified_only=frozenset(entry.tool.name for entry in entries if entry.verified_only),
        )

    def check_access(self, name: str, context: AgentRuntimeContext) -> None:
        if name in self.verified_only:
            require_verified(context)
