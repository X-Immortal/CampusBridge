from typing import Annotated, TypedDict

from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel


class ApiModel(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)


class ApiInput(ApiModel):
    model_config = ConfigDict(extra="forbid")


PositiveId = Annotated[int, Field(gt=0, lt=2**63, strict=True)]
Page = Annotated[int, Field(ge=1, le=100_000)]
Size = Annotated[int, Field(ge=1, le=10)]


class PendingApproval(TypedDict):
    approval_id: str
    action_name: str
    action_title: str
    tool_call_id: str
    locked_params: dict
    param_digest: str
    risk_summary: str
    created_at: str
