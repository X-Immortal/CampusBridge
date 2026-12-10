import logging
import re
from uuid import uuid4

from fastapi import FastAPI, Request
from fastapi.encoders import jsonable_encoder
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException

from campusbridge_agent.clients.business_api import BusinessApiError

logger = logging.getLogger(__name__)
TRACE_PATTERN = re.compile(r"[A-Za-z0-9._:-]{1,128}")


class ApiError(Exception):
    def __init__(self, status: int, code: str, message: str, errors: list | None = None):
        super().__init__(code)
        self.status = status
        self.code = code
        self.message = message
        self.errors = errors or []


def reply(request: Request, data=None, status: int = 200) -> JSONResponse:
    return envelope(request, status, {"code": "SUCCESS", "message": "ok", "data": data})


def envelope(request: Request, status: int, body: dict) -> JSONResponse:
    trace_id = request.state.trace_id
    body["meta"] = {"requestId": trace_id}
    return JSONResponse(jsonable_encoder(body), status, headers={"X-Trace-Id": trace_id})


def error_reply(request: Request, error: ApiError) -> JSONResponse:
    return envelope(
        request,
        error.status,
        {
            "code": error.code,
            "message": error.message,
            "errors": error.errors,
        },
    )


def install_responses(app: FastAPI) -> None:
    @app.middleware("http")
    async def trace_request(request: Request, call_next):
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
            return error_reply(request, ApiError(500, "INTERNAL_ERROR", "服务暂时无法完成请求"))
        response.headers["X-Trace-Id"] = request.state.trace_id
        return response

    @app.exception_handler(ApiError)
    async def handle_api_error(request: Request, error: ApiError):
        return error_reply(request, error)

    @app.exception_handler(BusinessApiError)
    async def handle_business_error(request: Request, error: BusinessApiError):
        return error_reply(
            request,
            ApiError(
                error.http_status,
                error.error_code,
                error.message,
                error.field_errors,
            ),
        )

    @app.exception_handler(RequestValidationError)
    async def handle_validation(request: Request, error: RequestValidationError):
        fields = [
            {"field": ".".join(map(str, field["loc"])), "message": field["type"]}
            for field in error.errors()
        ]
        return error_reply(
            request, ApiError(400, "VALIDATION_FAILED", "请求参数不符合约束", fields)
        )

    @app.exception_handler(HTTPException)
    async def handle_http(request: Request, error: HTTPException):
        code = "RESOURCE_NOT_FOUND" if error.status_code == 404 else "HTTP_ERROR"
        return error_reply(request, ApiError(error.status_code, code, str(error.detail)))
