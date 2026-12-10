from http import HTTPStatus
from typing import Any

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_login_view import ApiResponseLoginView
from ...models.error_response import ErrorResponse
from ...models.login_request import LoginRequest
from ...types import UNSET, Response, Unset


def _get_kwargs(
    *,
    body: LoginRequest,
    cb_refresh: str | Unset = UNSET,
) -> dict[str, Any]:
    headers: dict[str, Any] = {}

    cookies = {}
    if cb_refresh is not UNSET:
        cookies["CB-REFRESH"] = cb_refresh

    _kwargs: dict[str, Any] = {
        "method": "post",
        "url": "/auth/login",
        "cookies": cookies,
    }

    _kwargs["json"] = body.to_dict()

    headers["Content-Type"] = "application/json"

    _kwargs["headers"] = headers
    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponseLoginView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponseLoginView.from_dict(response.json())

        return response_200

    if response.status_code == 400:
        response_400 = ErrorResponse.from_dict(response.json())

        return response_400

    if response.status_code == 401:
        response_401 = ErrorResponse.from_dict(response.json())

        return response_401

    if response.status_code == 403:
        response_403 = ErrorResponse.from_dict(response.json())

        return response_403

    if response.status_code == 429:
        response_429 = ErrorResponse.from_dict(response.json())

        return response_429

    if response.status_code == 503:
        response_503 = ErrorResponse.from_dict(response.json())

        return response_503

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponseLoginView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    *,
    client: AuthenticatedClient,
    body: LoginRequest,
    cb_refresh: str | Unset = UNSET,
) -> Response[ApiResponseLoginView | ErrorResponse]:
    """登录并建立刷新会话

    Args:
        cb_refresh (str | Unset):
        body (LoginRequest):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseLoginView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        body=body,
        cb_refresh=cb_refresh,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    *,
    client: AuthenticatedClient,
    body: LoginRequest,
    cb_refresh: str | Unset = UNSET,
) -> ApiResponseLoginView | ErrorResponse | None:
    """登录并建立刷新会话

    Args:
        cb_refresh (str | Unset):
        body (LoginRequest):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseLoginView | ErrorResponse
    """

    return sync_detailed(
        client=client,
        body=body,
        cb_refresh=cb_refresh,
    ).parsed


async def asyncio_detailed(
    *,
    client: AuthenticatedClient,
    body: LoginRequest,
    cb_refresh: str | Unset = UNSET,
) -> Response[ApiResponseLoginView | ErrorResponse]:
    """登录并建立刷新会话

    Args:
        cb_refresh (str | Unset):
        body (LoginRequest):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseLoginView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        body=body,
        cb_refresh=cb_refresh,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    *,
    client: AuthenticatedClient,
    body: LoginRequest,
    cb_refresh: str | Unset = UNSET,
) -> ApiResponseLoginView | ErrorResponse | None:
    """登录并建立刷新会话

    Args:
        cb_refresh (str | Unset):
        body (LoginRequest):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseLoginView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            client=client,
            body=body,
            cb_refresh=cb_refresh,
        )
    ).parsed
