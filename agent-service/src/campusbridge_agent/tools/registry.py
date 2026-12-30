from dataclasses import dataclass
from typing import Any

from jsonschema import Draft202012Validator, FormatChecker
from langchain_core.tools import BaseTool
from pydantic import BaseModel, TypeAdapter

from campusbridge_agent.clients.business_api import BusinessApi, BusinessApiError
from campusbridge_agent.clients.generated.operations import OPERATIONS
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import Deadline
from campusbridge_agent.tools.catalog import VERIFIED_ONLY
from campusbridge_agent.tools.common import business_tool

WRITE_TOOLS = frozenset(name for name, op in OPERATIONS.items() if op.writing)
FORMATS = FormatChecker()
DEADLINE = TypeAdapter(Deadline)


@FORMATS.checks("date-time", raises=ValueError)
def _check_deadline(value: object) -> bool:
    DEADLINE.validate_python(value)
    return True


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
    validators: dict[str, Draft202012Validator]
    verified_only: frozenset[str] = VERIFIED_ONLY

    @classmethod
    def build(cls, business: BusinessApi) -> "ToolRegistry":
        return cls(
            tools={name: business_tool(name, op, business) for name, op in OPERATIONS.items()},
            validators={
                name: Draft202012Validator(op.schema, format_checker=FORMATS)
                for name, op in OPERATIONS.items()
            },
        )

    def validate(self, name: str, args: dict[str, Any], context: AgentRuntimeContext) -> None:
        if name in self.verified_only and not context.verified:
            raise BusinessApiError(
                AgentErrorCode.ACCESS_DENIED, "请先完成实名认证，已通过审核时请刷新登录资格"
            )
        # LangChain forwards JSON Schema arguments unchanged. Check them before any approval.
        if error := next(self.validators[name].iter_errors(args), None):
            raise BusinessApiError(
                AgentErrorCode.VALIDATION_FAILED,
                "工具参数不符合约束",
                [{"field": error.json_path, "message": error.message}],
            )
