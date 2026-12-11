from http import HTTPStatus
from typing import Any

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_paged_result_admin_user_view import (
    ApiResponsePagedResultAdminUserView,
)
from ...models.error_response import ErrorResponse
from ...types import UNSET, Response, Unset


def _get_kwargs(
    *,
    keyword: str | Unset = UNSET,
    enabled: bool | Unset = UNSET,
    verified: bool | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

    params["keyword"] = keyword

    params["enabled"] = enabled

    params["verified"] = verified

    params["page"] = page

    params["size"] = size

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/admin/users",
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponsePagedResultAdminUserView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponsePagedResultAdminUserView.from_dict(response.json())

        return response_200

    if response.status_code == 401:
        response_401 = ErrorResponse.from_dict(response.json())

        return response_401

    if response.status_code == 403:
        response_403 = ErrorResponse.from_dict(response.json())

        return response_403

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponsePagedResultAdminUserView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    *,
    client: AuthenticatedClient,
    keyword: str | Unset = UNSET,
    enabled: bool | Unset = UNSET,
    verified: bool | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultAdminUserView | ErrorResponse]:
    """分页检索用户账号

     需要当前账号具有 ADMIN 角色。

    Args:
        keyword (str | Unset):
        enabled (bool | Unset):
        verified (bool | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultAdminUserView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        keyword=keyword,
        enabled=enabled,
        verified=verified,
        page=page,
        size=size,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    *,
    client: AuthenticatedClient,
    keyword: str | Unset = UNSET,
    enabled: bool | Unset = UNSET,
    verified: bool | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultAdminUserView | ErrorResponse | None:
    """分页检索用户账号

     需要当前账号具有 ADMIN 角色。

    Args:
        keyword (str | Unset):
        enabled (bool | Unset):
        verified (bool | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultAdminUserView | ErrorResponse
    """

    return sync_detailed(
        client=client,
        keyword=keyword,
        enabled=enabled,
        verified=verified,
        page=page,
        size=size,
    ).parsed


async def asyncio_detailed(
    *,
    client: AuthenticatedClient,
    keyword: str | Unset = UNSET,
    enabled: bool | Unset = UNSET,
    verified: bool | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultAdminUserView | ErrorResponse]:
    """分页检索用户账号

     需要当前账号具有 ADMIN 角色。

    Args:
        keyword (str | Unset):
        enabled (bool | Unset):
        verified (bool | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultAdminUserView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        keyword=keyword,
        enabled=enabled,
        verified=verified,
        page=page,
        size=size,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    *,
    client: AuthenticatedClient,
    keyword: str | Unset = UNSET,
    enabled: bool | Unset = UNSET,
    verified: bool | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultAdminUserView | ErrorResponse | None:
    """分页检索用户账号

     需要当前账号具有 ADMIN 角色。

    Args:
        keyword (str | Unset):
        enabled (bool | Unset):
        verified (bool | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultAdminUserView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            client=client,
            keyword=keyword,
            enabled=enabled,
            verified=verified,
            page=page,
            size=size,
        )
    ).parsed
