from http import HTTPStatus
from typing import Any

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_paged_result_notification_view import (
    ApiResponsePagedResultNotificationView,
)
from ...models.error_response import ErrorResponse
from ...models.list_1_category import List1Category
from ...models.list_1_types_item import List1TypesItem
from ...types import UNSET, Response, Unset


def _get_kwargs(
    *,
    unread_only: bool | Unset = UNSET,
    category: List1Category | Unset = UNSET,
    types: list[List1TypesItem] | Unset = UNSET,
    keyword: str | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

    params["unreadOnly"] = unread_only

    json_category: str | Unset = UNSET
    if not isinstance(category, Unset):
        json_category = category.value

    params["category"] = json_category

    json_types: list[str] | Unset = UNSET
    if not isinstance(types, Unset):
        json_types = []
        for types_item_data in types:
            types_item = types_item_data.value
            json_types.append(types_item)

    params["types"] = json_types

    params["keyword"] = keyword

    params["page"] = page

    params["size"] = size

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/notifications",
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponsePagedResultNotificationView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponsePagedResultNotificationView.from_dict(response.json())

        return response_200

    if response.status_code == 400:
        response_400 = ErrorResponse.from_dict(response.json())

        return response_400

    if response.status_code == 401:
        response_401 = ErrorResponse.from_dict(response.json())

        return response_401

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponsePagedResultNotificationView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    *,
    client: AuthenticatedClient,
    unread_only: bool | Unset = UNSET,
    category: List1Category | Unset = UNSET,
    types: list[List1TypesItem] | Unset = UNSET,
    keyword: str | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultNotificationView | ErrorResponse]:
    """分页查询本人通知

    Args:
        unread_only (bool | Unset):
        category (List1Category | Unset):
        types (list[List1TypesItem] | Unset):
        keyword (str | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultNotificationView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        unread_only=unread_only,
        category=category,
        types=types,
        keyword=keyword,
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
    unread_only: bool | Unset = UNSET,
    category: List1Category | Unset = UNSET,
    types: list[List1TypesItem] | Unset = UNSET,
    keyword: str | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultNotificationView | ErrorResponse | None:
    """分页查询本人通知

    Args:
        unread_only (bool | Unset):
        category (List1Category | Unset):
        types (list[List1TypesItem] | Unset):
        keyword (str | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultNotificationView | ErrorResponse
    """

    return sync_detailed(
        client=client,
        unread_only=unread_only,
        category=category,
        types=types,
        keyword=keyword,
        page=page,
        size=size,
    ).parsed


async def asyncio_detailed(
    *,
    client: AuthenticatedClient,
    unread_only: bool | Unset = UNSET,
    category: List1Category | Unset = UNSET,
    types: list[List1TypesItem] | Unset = UNSET,
    keyword: str | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultNotificationView | ErrorResponse]:
    """分页查询本人通知

    Args:
        unread_only (bool | Unset):
        category (List1Category | Unset):
        types (list[List1TypesItem] | Unset):
        keyword (str | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultNotificationView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        unread_only=unread_only,
        category=category,
        types=types,
        keyword=keyword,
        page=page,
        size=size,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    *,
    client: AuthenticatedClient,
    unread_only: bool | Unset = UNSET,
    category: List1Category | Unset = UNSET,
    types: list[List1TypesItem] | Unset = UNSET,
    keyword: str | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultNotificationView | ErrorResponse | None:
    """分页查询本人通知

    Args:
        unread_only (bool | Unset):
        category (List1Category | Unset):
        types (list[List1TypesItem] | Unset):
        keyword (str | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultNotificationView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            client=client,
            unread_only=unread_only,
            category=category,
            types=types,
            keyword=keyword,
            page=page,
            size=size,
        )
    ).parsed
