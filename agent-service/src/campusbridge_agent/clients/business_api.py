from collections.abc import Awaitable, Callable, Mapping
from contextvars import ContextVar
from dataclasses import dataclass
from typing import Literal, Protocol, TypedDict

import httpx2

from campusbridge_agent.clients.generated.api.discovery import list_content
from campusbridge_agent.clients.generated.client import AuthenticatedClient
from campusbridge_agent.clients.generated.errors import UnexpectedStatus
from campusbridge_agent.clients.generated.models.api_response_void import ApiResponseVoid
from campusbridge_agent.clients.generated.models.error_response import ErrorResponse
from campusbridge_agent.clients.generated.types import File
from campusbridge_agent.errors import AgentErrorCode
from campusbridge_agent.errors import BusinessApiError as BusinessApiError
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import JsonObject

_request_context: ContextVar[AgentRuntimeContext | None] = ContextVar(
    "business_context", default=None
)


class WriteNotSent(BusinessApiError):
    """Connection failed before an HTTP request could be sent."""


class DataEnvelope[T](Protocol):
    @property
    def data(self) -> T: ...


class OperationResponse[T](Protocol):
    @property
    def status_code(self) -> int: ...

    @property
    def parsed(self) -> DataEnvelope[T] | ErrorResponse | File | None: ...

    @property
    def headers(self) -> Mapping[str, str]: ...


class ToolSchema(TypedDict):
    type: Literal["object"]
    properties: dict[str, JsonObject]
    required: list[str]
    additionalProperties: Literal[False]


@dataclass(frozen=True)
class Operation[T]:
    """A generated binding between one tool schema and one SDK operation."""

    summary: str
    writing: bool
    schema: ToolSchema
    invoke: Callable[[AuthenticatedClient, JsonObject], Awaitable[OperationResponse[T]]]


def invalid_response() -> BusinessApiError:
    return BusinessApiError(AgentErrorCode.BUSINESS_API_INVALID_RESPONSE, "校园服务响应格式异常")


async def _authorize(request: httpx2.Request) -> None:
    context = _request_context.get()
    request.headers.pop("Cookie", None)
    if context:
        request.headers["Authorization"] = f"Bearer {context.bearer_token}"
        request.headers["X-Trace-Id"] = context.trace_id


async def _check_authentication(response: httpx2.Response) -> None:
    if response.status_code != 401:
        return
    context = _request_context.get()
    if context:
        context.run.stop(AgentErrorCode.AUTHENTICATION_REQUIRED)
    # A lost error body does not change the server's authentication decision.
    try:
        await response.aread()
    except httpx2.RequestError as exc:
        raise BusinessApiError(AgentErrorCode.AUTHENTICATION_REQUIRED, "登录已失效") from exc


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
            event_hooks={"request": [_authorize], "response": [_check_authentication]},
        )
        # The shared transport attaches credentials from the current request only.
        self.client = AuthenticatedClient(
            base_url=url, token="", raise_on_unexpected_status=True
        ).set_async_httpx_client(self.http)

    async def close(self) -> None:
        await self.http.aclose()

    async def call[T](
        self,
        context: AgentRuntimeContext | None,
        operation: Awaitable[OperationResponse[T]],
    ) -> T | File | None:
        marker = _request_context.set(context)
        try:
            response = await operation
            if response.status_code == 204:
                return None
            envelope = response.parsed
            if isinstance(envelope, File):
                # The SDK exposes the payload and Content-Type separately.
                envelope.mime_type = (
                    response.headers.get("content-type", "").partition(";")[0].strip().lower()
                )
                if not envelope.mime_type.startswith("image/"):
                    raise invalid_response()
                return envelope
            if isinstance(envelope, ErrorResponse):
                raise BusinessApiError(
                    envelope.code,
                    envelope.message,
                    [{"field": issue.field, "message": issue.message} for issue in envelope.errors],
                    http_status=response.status_code,
                )
            if envelope is None:
                raise invalid_response()
            # The SDK passes primitive JSON values through, including null on scalar endpoints.
            if (envelope.data is None) != isinstance(envelope, ApiResponseVoid):
                raise invalid_response()
            return envelope.data
        except (httpx2.ConnectError, httpx2.ConnectTimeout, httpx2.PoolTimeout) as exc:
            raise WriteNotSent(AgentErrorCode.SERVICE_UNAVAILABLE, "未能连接校园服务") from exc
        except httpx2.RequestError as exc:
            raise BusinessApiError(AgentErrorCode.SERVICE_UNAVAILABLE, "校园服务暂不可用") from exc
        except (UnexpectedStatus, AttributeError, KeyError, TypeError, ValueError) as exc:
            raise invalid_response() from exc
        finally:
            _request_context.reset(marker)

    async def healthy(self) -> bool:
        try:
            await self.call(None, list_content.asyncio_detailed(client=self.client, size=1))
        except BusinessApiError:
            return False
        return True
