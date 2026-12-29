import logging
from collections.abc import Awaitable
from contextvars import ContextVar
from typing import Literal, Protocol, overload

import httpx2
from pydantic import BaseModel, Field, ValidationError

from campusbridge_agent.clients.generated.api.discovery import list_content
from campusbridge_agent.clients.generated.client import AuthenticatedClient
from campusbridge_agent.clients.generated.models.error_response import ErrorResponse
from campusbridge_agent.clients.generated.types import Unset
from campusbridge_agent.errors import AgentErrorCode, BusinessCode, FieldIssue
from campusbridge_agent.errors import BusinessApiError as BusinessApiError
from campusbridge_agent.runtime import AgentRuntimeContext

logger = logging.getLogger(__name__)
_request_context: ContextVar[AgentRuntimeContext | None] = ContextVar(
    "business_context", default=None
)


class WriteNotSent(BusinessApiError):
    """A failed lookup or connection left the business record untouched."""


class DataEnvelope[T](Protocol):
    @property
    def code(self) -> str | Unset: ...

    @property
    def data(self) -> T | Unset: ...


class OperationResponse[T](Protocol):
    @property
    def status_code(self) -> int: ...

    @property
    def parsed(self) -> DataEnvelope[T] | ErrorResponse | None: ...


def invalid_response() -> BusinessApiError:
    return BusinessApiError(AgentErrorCode.BUSINESS_API_INVALID_RESPONSE, "校园服务响应格式异常")


def required[T](value: T | Unset) -> T:
    if isinstance(value, Unset):
        raise invalid_response()
    return value


def or_else[T](value: T | Unset, default: T) -> T:
    return default if isinstance(value, Unset) else value


class BusinessFailure(BaseModel):
    code: BusinessCode | None = Field(default=None, union_mode="left_to_right")
    message: str | None = None
    errors: list[FieldIssue] | None = None


async def _authorize(request: httpx2.Request) -> None:
    context = _request_context.get()
    request.headers.pop("Cookie", None)
    if context:
        if context.run.stopping:
            raise BusinessApiError(AgentErrorCode.RUN_CANCELLED, "本次运行已停止")
        if request.method not in ("GET", "HEAD", "OPTIONS"):
            context.run.write_started = True
        request.headers["Authorization"] = f"Bearer {context.bearer_token}"
        request.headers["X-Trace-Id"] = context.trace_id


async def _check_response(response: httpx2.Response) -> None:
    if response.is_success:
        return
    try:
        error = BusinessFailure.model_validate_json(await response.aread())
    except ValidationError:
        error = BusinessFailure()
    defaults = {
        400: AgentErrorCode.VALIDATION_FAILED,
        401: AgentErrorCode.AUTHENTICATION_REQUIRED,
        403: AgentErrorCode.ACCESS_DENIED,
        404: AgentErrorCode.RESOURCE_NOT_FOUND,
        409: AgentErrorCode.BUSINESS_CONFLICT,
    }
    default = defaults.get(response.status_code, AgentErrorCode.BUSINESS_API_ERROR)
    context = _request_context.get()
    if context and response.status_code == 401:
        context.run.authentication_required = True
    logger.info(
        "Business API refused request trace_id=%s status=%s code=%s",
        context.trace_id if context else None,
        response.status_code,
        error.code or default,
    )
    raise BusinessApiError(
        default,
        error.message or "校园服务无法完成请求",
        error.errors,
        http_status=response.status_code,
        external_code=error.code,
    )


class BusinessApi:
    def __init__(
        self, base_url: str, *, transport: httpx2.AsyncBaseTransport | None = None
    ) -> None:
        url = f"{base_url.rstrip('/')}/api/v1"
        self.http = httpx2.AsyncClient(
            base_url=url,
            timeout=httpx2.Timeout(10.0, connect=3.0),
            follow_redirects=False,
            transport=transport,
            event_hooks={"request": [_authorize], "response": [_check_response]},
        )
        # The shared transport attaches credentials from the current request only.
        self.client = AuthenticatedClient(base_url=url, token="").set_async_httpx_client(self.http)

    async def close(self) -> None:
        await self.http.aclose()

    @overload
    async def call[T](
        self,
        context: AgentRuntimeContext | None,
        operation: Awaitable[OperationResponse[T]],
        *,
        optional: Literal[False] = False,
    ) -> T: ...

    @overload
    async def call[T](
        self,
        context: AgentRuntimeContext | None,
        operation: Awaitable[OperationResponse[T]],
        *,
        optional: Literal[True],
    ) -> T | None: ...

    async def call[T](
        self,
        context: AgentRuntimeContext | None,
        operation: Awaitable[OperationResponse[T]],
        *,
        optional: bool = False,
    ) -> T | None:
        marker = _request_context.set(context)
        try:
            response = await operation
            if optional and response.status_code == 204:
                return None
            envelope = response.parsed
            if (
                envelope is None
                or isinstance(envelope, ErrorResponse)
                or envelope.code != "SUCCESS"
            ):
                raise invalid_response()
            if optional and isinstance(envelope.data, Unset):
                return None
            return required(envelope.data)
        except (httpx2.ConnectError, httpx2.ConnectTimeout, httpx2.PoolTimeout) as exc:
            raise WriteNotSent(AgentErrorCode.SERVICE_UNAVAILABLE, "未能连接校园服务") from exc
        except httpx2.RequestError as exc:
            raise BusinessApiError(AgentErrorCode.SERVICE_UNAVAILABLE, "校园服务暂不可用") from exc
        except (AttributeError, KeyError, TypeError, ValueError) as exc:
            raise invalid_response() from exc
        finally:
            _request_context.reset(marker)

    async def read_record[T](
        self, context: AgentRuntimeContext, operation: Awaitable[OperationResponse[T]]
    ) -> T:
        """Read the record whose version or ownership a tool may need before writing."""
        try:
            return await self.call(context, operation)
        except BusinessApiError as exc:
            if exc.http_status < 500:
                raise
            raise WriteNotSent(
                AgentErrorCode.SERVICE_UNAVAILABLE, "暂时无法读取业务记录，请重试"
            ) from exc

    async def healthy(self) -> bool:
        try:
            await self.call(None, list_content.asyncio_detailed(client=self.client, size=1))
        except BusinessApiError:
            return False
        return True
