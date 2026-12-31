import logging
import re
from typing import Literal
from uuid import uuid4

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException
from starlette.middleware.base import RequestResponseEndpoint
from starlette.responses import Response

from campusbridge_agent.clients.generated.models.error_response_code import ErrorResponseCode
from campusbridge_agent.errors import AgentError, AgentErrorCode, ApiError, FieldIssue
from campusbridge_agent.schemas import ApiModel

logger = logging.getLogger(__name__)
TRACE_PATTERN = re.compile(r"[A-Za-z0-9._:-]{1,128}")


class ResponseMeta(ApiModel):
    request_id: str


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


def reply[T](request: Request, data: T) -> ApiResponse[T]:
    return ApiResponse(
        code="SUCCESS",
        message="ok",
        data=data,
        meta=ResponseMeta(request_id=request.state.trace_id),
    )


def error_reply(request: Request, error: AgentError) -> JSONResponse:
    body = ErrorResponse(
        code=error.code,
        message=error.message,
        errors=error.errors,
        meta=ResponseMeta(request_id=request.state.trace_id),
    )
    return JSONResponse(body.model_dump(mode="json", by_alias=True), status_code=error.http_status)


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
        fields: list[FieldIssue] = [
            {"field": ".".join(map(str, field["loc"])), "message": field["type"]}
            for field in error.errors()
        ]
        return error_reply(
            request, ApiError(AgentErrorCode.VALIDATION_FAILED, "请求参数不符合约束", fields)
        )

    @app.exception_handler(HTTPException)
    async def handle_http(request: Request, error: HTTPException) -> JSONResponse:
        code = (
            AgentErrorCode.RESOURCE_NOT_FOUND
            if error.status_code == 404
            else AgentErrorCode.HTTP_ERROR
        )
        return error_reply(
            request, ApiError(code, str(error.detail), http_status=error.status_code)
        )
