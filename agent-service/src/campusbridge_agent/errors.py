from enum import StrEnum
from typing import Annotated

from pydantic import StringConstraints
from typing_extensions import TypedDict

from campusbridge_agent.clients.generated.models.error_response_code import ErrorResponseCode


class FieldIssue(TypedDict):
    field: str
    message: str


type BusinessCode = (
    ErrorResponseCode | Annotated[str, StringConstraints(pattern=r"^[A-Z][A-Z0-9_]{0,79}$")]
)


class AgentErrorCode(StrEnum):
    http_status: int

    def __new__(cls, code: str, http_status: int) -> "AgentErrorCode":
        member = str.__new__(cls, code)
        member._value_ = code
        member.http_status = http_status
        return member

    VALIDATION_FAILED = ("VALIDATION_FAILED", 400)
    AUTHENTICATION_REQUIRED = ("AUTHENTICATION_REQUIRED", 401)
    ACCESS_DENIED = ("ACCESS_DENIED", 403)
    RESOURCE_NOT_FOUND = ("RESOURCE_NOT_FOUND", 404)
    APPROVAL_STALE = ("APPROVAL_STALE", 409)
    INTERRUPT_PENDING = ("INTERRUPT_PENDING", 409)
    BUSINESS_CONFLICT = ("BUSINESS_CONFLICT", 409)
    RUN_ALREADY_ACTIVE = ("RUN_ALREADY_ACTIVE", 409)
    REVIEW_ONE_ACTION = ("REVIEW_ONE_ACTION", 409)
    REJECTED = ("REJECTED", 409)
    WRITE_ALREADY_ATTEMPTED = ("WRITE_ALREADY_ATTEMPTED", 409)
    RUN_CANCELLED = ("RUN_CANCELLED", 409)
    AGENT_RUN_FAILED = ("AGENT_RUN_FAILED", 500)
    INTERNAL_ERROR = ("INTERNAL_ERROR", 500)
    BUSINESS_API_ERROR = ("BUSINESS_API_ERROR", 502)
    BUSINESS_API_INVALID_RESPONSE = ("BUSINESS_API_INVALID_RESPONSE", 502)
    SERVICE_UNAVAILABLE = ("SERVICE_UNAVAILABLE", 503)
    HTTP_ERROR = ("HTTP_ERROR", 500)


class AgentError(Exception):
    def __init__(
        self,
        code: AgentErrorCode,
        message: str,
        errors: list[FieldIssue] | None = None,
        *,
        http_status: int | None = None,
        external_code: BusinessCode | None = None,
    ) -> None:
        self.code = external_code or code
        self.http_status = code.http_status if http_status is None else http_status
        self.message = message
        self.errors = errors or []
        super().__init__(self.code)


class ApiError(AgentError):
    pass


class BusinessApiError(AgentError):
    pass


UNCERTAIN_WRITE_NOTICE = "刚才请求超时或服务异常，请先核对任务/状态是否已生效，未生效再重新发起"
