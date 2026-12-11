import json
import logging
import re
from collections.abc import Awaitable, Callable
from contextvars import ContextVar
from typing import Any, Literal, Protocol, overload

import httpx2

from campusbridge_agent.auth import AgentRuntimeContext
from campusbridge_agent.clients.generated.api.discovery import list_content
from campusbridge_agent.clients.generated.client import Client
from campusbridge_agent.clients.generated.models.error_response import ErrorResponse
from campusbridge_agent.clients.generated.types import Unset
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.errors import BusinessApiError as BusinessApiError

logger = logging.getLogger(__name__)
ERROR_CODE = re.compile(r"[A-Z][A-Z0-9_]{0,79}")
_request_context: ContextVar[AgentRuntimeContext | None] = ContextVar(
    "business_context", default=None
)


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


type Operation[T] = Callable[..., Awaitable[OperationResponse[T]]]


def invalid_response() -> BusinessApiError:
    return BusinessApiError(AgentErrorCode.BUSINESS_API_INVALID_RESPONSE, "校园服务响应格式异常")


def required[T](value: T | Unset) -> T:
    if isinstance(value, Unset):
        raise invalid_response()
    return value


def or_else[T](value: T | Unset, default: T) -> T:
    return default if isinstance(value, Unset) else value


def _envelope(content: bytes) -> dict[str, Any]:
    try:
        value = json.loads(content)
    except (ValueError, UnicodeError):
        return {}
    return value if isinstance(value, dict) else {}


async def _authorize(request: httpx2.Request) -> None:
    context = _request_context.get()
    request.headers.pop("Cookie", None)
    if context:
        request.headers["Authorization"] = f"Bearer {context.bearer_token}"
        request.headers["X-Trace-Id"] = context.trace_id


async def _check_response(response: httpx2.Response) -> None:
    if response.is_success:
        return
    error = _envelope(await response.aread())
    defaults = {
        400: AgentErrorCode.VALIDATION_FAILED,
        401: AgentErrorCode.AUTHENTICATION_REQUIRED,
        403: AgentErrorCode.ACCESS_DENIED,
        404: AgentErrorCode.RESOURCE_NOT_FOUND,
        409: AgentErrorCode.BUSINESS_CONFLICT,
    }
    default = defaults.get(response.status_code, AgentErrorCode.BUSINESS_API_ERROR)
    code = error.get("code")
    if not isinstance(code, str) or not ERROR_CODE.fullmatch(code):
        code = None
    context = _request_context.get()
    logger.info(
        "Business API refused request trace_id=%s status=%s code=%s",
        context.trace_id if context else None,
        response.status_code,
        code or default,
    )
    raise BusinessApiError(
        default,
        error.get("message") or "校园服务无法完成请求",
        error.get("errors"),
        http_status=(
            response.status_code
            if response.status_code in {400, 401, 403, 404, 409, 422, 429}
            else 502
        ),
        external_code=code,
    )


def _omit_nullable_fields(value: Any) -> Any:
    if isinstance(value, dict):
        return {key: _omit_nullable_fields(item) for key, item in value.items() if item is not None}
    if isinstance(value, list):
        return [_omit_nullable_fields(item) for item in value]
    return value


class _GeneratedResponse(httpx2.Response):
    def json(self, **kwargs: Any) -> Any:
        # Spring may serialize optional DTO fields as null, while OpenAPI marks them absent.
        payload = super().json(**kwargs)
        if isinstance(payload, dict) and "data" in payload:
            if payload["data"] is None:
                payload.pop("data")
            else:
                payload["data"] = _omit_nullable_fields(payload["data"])
        return payload


class _GeneratedHttpClient(httpx2.AsyncClient):
    async def request(self, *args: Any, **kwargs: Any) -> httpx2.Response:
        response = await super().request(*args, **kwargs)
        return _GeneratedResponse(
            response.status_code,
            headers=response.headers,
            content=response.content,
            request=response.request,
            extensions=response.extensions,
        )


class BusinessApi:
    def __init__(self, base_url: str, *, transport: httpx2.AsyncBaseTransport | None = None):
        url = f"{base_url.rstrip('/')}/api/v1"
        self.http = _GeneratedHttpClient(
            base_url=url,
            timeout=httpx2.Timeout(10.0, connect=3.0),
            follow_redirects=False,
            transport=transport,
            event_hooks={"request": [_authorize], "response": [_check_response]},
        )
        self.client = Client(base_url=url).set_async_httpx_client(self.http)

    async def close(self) -> None:
        await self.http.aclose()

    @overload
    async def call[T](
        self,
        operation: Operation[T],
        context: AgentRuntimeContext | None,
        *,
        optional: Literal[False] = False,
        **kwargs: Any,
    ) -> T: ...

    @overload
    async def call[T](
        self,
        operation: Operation[T],
        context: AgentRuntimeContext | None,
        *,
        optional: Literal[True],
        **kwargs: Any,
    ) -> T | None: ...

    async def call[T](
        self,
        operation: Operation[T],
        context: AgentRuntimeContext | None,
        *,
        optional: bool = False,
        **kwargs: Any,
    ) -> T | None:
        marker = _request_context.set(context)
        try:
            response = await operation(client=self.client, **kwargs)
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
        except httpx2.RequestError as exc:
            raise BusinessApiError(AgentErrorCode.SERVICE_UNAVAILABLE, "校园服务暂不可用") from exc
        except (AttributeError, KeyError, TypeError, ValueError) as exc:
            raise invalid_response() from exc
        finally:
            _request_context.reset(marker)

    async def healthy(self) -> bool:
        try:
            await self.call(list_content.asyncio_detailed, None, size=1)
        except BusinessApiError:
            return False
        return True
