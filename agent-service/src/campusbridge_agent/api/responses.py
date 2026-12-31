import logging
import re
from datetime import datetime
from typing import Any, Literal
from uuid import uuid4

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException
from starlette.middleware.base import RequestResponseEndpoint
from starlette.responses import Response

from campusbridge_agent.clients.generated.models.error_response_code import ErrorResponseCode
from campusbridge_agent.errors import AgentError, AgentErrorCode, ApiError, FieldIssue
from campusbridge_agent.schemas import BUSINESS_ZONE, ApiModel

logger = logging.getLogger(__name__)
TRACE_PATTERN = re.compile(r"[A-Za-z0-9._:-]{1,128}")


class ResponseMeta(ApiModel):
    request_id: str
    timestamp: datetime

    @classmethod
    def current(cls, request: Request) -> "ResponseMeta":
        return cls(request_id=request.state.trace_id, timestamp=datetime.now(BUSINESS_ZONE))


class ApiResponse[T](ApiModel):
    code: Literal["SUCCESS"]
    message: Literal["ok"]
    data: T
    meta: ResponseMeta


class ErrorResponse(ApiModel):
    code: AgentErrorCode | ErrorResponseCode
    message: str
    errors: list[FieldIssue]
    meta: ResponseMeta


def error_responses(*statuses: int) -> dict[int | str, dict[str, Any]]:
    return {
        status: {"model": ErrorResponse, "description": HTTP_ERRORS[status][1]}
        for status in statuses
    }


def reply[T](request: Request, data: T) -> ApiResponse[T]:
    return ApiResponse(
        code="SUCCESS",
        message="ok",
        data=data,
        meta=ResponseMeta.current(request),
    )


def error_reply(request: Request, error: AgentError) -> JSONResponse:
    body = ErrorResponse(
        code=error.code,
        message=error.message,
        errors=error.errors,
        meta=ResponseMeta.current(request),
    )
    return JSONResponse(body.model_dump(mode="json", by_alias=True), status_code=error.http_status)


def validation_field(location: tuple[str | int, ...]) -> str | None:
    path = ""
    for part in location[1:]:
        if isinstance(part, int):
            path += f"[{part}]"
        else:
            path += f".{part}" if path else part
    return path or None


def validation_message(kind: str) -> str:
    match kind:
        case "missing":
            return "请填写此项"
        case "extra_forbidden":
            return "不支持此字段"
        case "string_too_short" | "string_too_long" | "too_short" | "too_long":
            return "长度不符合要求"
        case "greater_than" | "greater_than_equal" | "less_than" | "less_than_equal":
            return "数值超出允许范围"
        case "int_parsing" | "int_type" | "string_type" | "bool_type" | "list_type":
            return "字段类型不正确"
        case _:
            return "请检查填写内容"


HTTP_ERRORS = {
    400: (ErrorResponseCode.INVALID_REQUEST, "请求参数错误"),
    401: (ErrorResponseCode.AUTHENTICATION_REQUIRED, "请登录后再操作"),
    403: (ErrorResponseCode.ACCESS_DENIED, "无权执行此操作"),
    404: (ErrorResponseCode.RESOURCE_NOT_FOUND, "请求的资源不存在"),
    405: (ErrorResponseCode.METHOD_NOT_ALLOWED, "该请求方式不受支持"),
    406: (ErrorResponseCode.NOT_ACCEPTABLE, "无法提供所请求的响应格式"),
    409: (ErrorResponseCode.RESOURCE_CONFLICT, "资源状态冲突"),
    413: (ErrorResponseCode.REQUEST_TOO_LARGE, "请求内容过大"),
    415: (ErrorResponseCode.UNSUPPORTED_MEDIA_TYPE, "请求内容类型不受支持"),
    429: (ErrorResponseCode.RATE_LIMITED, "请求过于频繁，请稍后重试"),
    500: (ErrorResponseCode.INTERNAL_ERROR, "服务器内部错误"),
    503: (ErrorResponseCode.SERVICE_UNAVAILABLE, "服务暂时不可用，请稍后重试"),
}


def install_responses(app: FastAPI) -> None:
    @app.middleware("http")
    async def trace_request(request: Request, call_next: RequestResponseEndpoint) -> Response:
        supplied = request.headers.get("X-Trace-Id", "")
        request.state.trace_id = supplied if TRACE_PATTERN.fullmatch(supplied) else uuid4().hex
        try:
            response = await call_next(request)
        except Exception as exc:
            logger.error(
                "Request failed trace_id=%s error_type=%s",
                request.state.trace_id,
                type(exc).__name__,
            )
            response = error_reply(
                request, ApiError(AgentErrorCode.INTERNAL_ERROR, "服务暂时无法完成请求")
            )
        response.headers["X-Trace-Id"] = request.state.trace_id
        return response

    @app.exception_handler(AgentError)
    async def handle_agent_error(request: Request, error: AgentError) -> JSONResponse:
        return error_reply(request, error)

    @app.exception_handler(RequestValidationError)
    async def handle_validation(request: Request, error: RequestValidationError) -> JSONResponse:
        issues = error.errors()
        if any(issue["type"] == "json_invalid" for issue in issues):
            return error_reply(
                request,
                ApiError(ErrorResponseCode.INVALID_REQUEST, "请求参数错误", http_status=400),
            )
        fields: list[FieldIssue] = [
            {"field": validation_field(issue["loc"]), "message": validation_message(issue["type"])}
            for issue in issues
        ]
        return error_reply(
            request, ApiError(AgentErrorCode.VALIDATION_FAILED, "请检查填写内容", fields)
        )

    @app.exception_handler(HTTPException)
    async def handle_http(request: Request, error: HTTPException) -> JSONResponse:
        code, message = HTTP_ERRORS.get(error.status_code, (AgentErrorCode.HTTP_ERROR, "请求失败"))
        response = error_reply(request, ApiError(code, message, http_status=error.status_code))
        if error.headers:
            response.headers.update(error.headers)
        return response
