from enum import StrEnum
from typing import Any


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
    DRAFT_NOT_FOUND = ("DRAFT_NOT_FOUND", 404)
    APPROVAL_STALE = ("APPROVAL_STALE", 409)
    BUSINESS_CONFLICT = ("BUSINESS_CONFLICT", 409)
    DRAFT_VERSION_CONFLICT = ("DRAFT_VERSION_CONFLICT", 409)
    INSUFFICIENT_POINTS = ("INSUFFICIENT_POINTS", 409)
    POST_STATE_CONFLICT = ("POST_STATE_CONFLICT", 409)
    RUN_ALREADY_ACTIVE = ("RUN_ALREADY_ACTIVE", 409)
    TASK_DEADLINE_EXPIRED = ("TASK_DEADLINE_EXPIRED", 409)
    TASK_STATE_CONFLICT = ("TASK_STATE_CONFLICT", 409)
    ALREADY_CHECKED_IN_TODAY = ("ALREADY_CHECKED_IN_TODAY", 409)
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
        errors: list[Any] | None = None,
        *,
        http_status: int | None = None,
        external_code: str | None = None,
    ) -> None:
        self.code = external_code or code.value
        self.http_status = code.http_status if http_status is None else http_status
        self.message = message
        self.errors = errors or []
        super().__init__(self.code)


class ApiError(AgentError):
    pass


class BusinessApiError(AgentError):
    pass
