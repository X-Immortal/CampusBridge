from http import HTTPStatus
from typing import Any

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_paged_result_my_fulfillment_view import (
    ApiResponsePagedResultMyFulfillmentView,
)
from ...models.error_response import ErrorResponse
from ...models.list_my_fulfillments_role import ListMyFulfillmentsRole
from ...models.list_my_fulfillments_status import ListMyFulfillmentsStatus
from ...types import UNSET, Response, Unset


def _get_kwargs(
    *,
    role: ListMyFulfillmentsRole | Unset = UNSET,
    status: ListMyFulfillmentsStatus | Unset = UNSET,
    keyword: str | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

    json_role: str | Unset = UNSET
    if not isinstance(role, Unset):
        json_role = role.value

    params["role"] = json_role

    json_status: str | Unset = UNSET
    if not isinstance(status, Unset):
        json_status = status.value

    params["status"] = json_status

    params["keyword"] = keyword

    params["page"] = page

    params["size"] = size

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/users/me/fulfillments",
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponsePagedResultMyFulfillmentView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponsePagedResultMyFulfillmentView.from_dict(
            response.json()
        )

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
) -> Response[ApiResponsePagedResultMyFulfillmentView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    *,
    client: AuthenticatedClient,
    role: ListMyFulfillmentsRole | Unset = UNSET,
    status: ListMyFulfillmentsStatus | Unset = UNSET,
    keyword: str | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultMyFulfillmentView | ErrorResponse]:
    """查询本人参与的履约

    Args:
        role (ListMyFulfillmentsRole | Unset):
        status (ListMyFulfillmentsStatus | Unset): 单次履约状态
        keyword (str | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultMyFulfillmentView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        role=role,
        status=status,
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
    role: ListMyFulfillmentsRole | Unset = UNSET,
    status: ListMyFulfillmentsStatus | Unset = UNSET,
    keyword: str | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultMyFulfillmentView | ErrorResponse | None:
    """查询本人参与的履约

    Args:
        role (ListMyFulfillmentsRole | Unset):
        status (ListMyFulfillmentsStatus | Unset): 单次履约状态
        keyword (str | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultMyFulfillmentView | ErrorResponse
    """

    return sync_detailed(
        client=client,
        role=role,
        status=status,
        keyword=keyword,
        page=page,
        size=size,
    ).parsed


async def asyncio_detailed(
    *,
    client: AuthenticatedClient,
    role: ListMyFulfillmentsRole | Unset = UNSET,
    status: ListMyFulfillmentsStatus | Unset = UNSET,
    keyword: str | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultMyFulfillmentView | ErrorResponse]:
    """查询本人参与的履约

    Args:
        role (ListMyFulfillmentsRole | Unset):
        status (ListMyFulfillmentsStatus | Unset): 单次履约状态
        keyword (str | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultMyFulfillmentView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        role=role,
        status=status,
        keyword=keyword,
        page=page,
        size=size,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    *,
    client: AuthenticatedClient,
    role: ListMyFulfillmentsRole | Unset = UNSET,
    status: ListMyFulfillmentsStatus | Unset = UNSET,
    keyword: str | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultMyFulfillmentView | ErrorResponse | None:
    """查询本人参与的履约

    Args:
        role (ListMyFulfillmentsRole | Unset):
        status (ListMyFulfillmentsStatus | Unset): 单次履约状态
        keyword (str | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultMyFulfillmentView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            client=client,
            role=role,
            status=status,
            keyword=keyword,
            page=page,
            size=size,
        )
    ).parsed
