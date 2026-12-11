from http import HTTPStatus
from typing import Any

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_paged_result_review_ticket_view import (
    ApiResponsePagedResultReviewTicketView,
)
from ...models.error_response import ErrorResponse
from ...models.tickets_status import TicketsStatus
from ...models.tickets_target_type import TicketsTargetType
from ...types import UNSET, Response, Unset


def _get_kwargs(
    *,
    status: TicketsStatus | Unset = UNSET,
    target_type: TicketsTargetType | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

    json_status: str | Unset = UNSET
    if not isinstance(status, Unset):
        json_status = status.value

    params["status"] = json_status

    json_target_type: str | Unset = UNSET
    if not isinstance(target_type, Unset):
        json_target_type = target_type.value

    params["targetType"] = json_target_type

    params["page"] = page

    params["size"] = size

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/admin/content-reviews",
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponsePagedResultReviewTicketView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponsePagedResultReviewTicketView.from_dict(response.json())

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
) -> Response[ApiResponsePagedResultReviewTicketView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    *,
    client: AuthenticatedClient,
    status: TicketsStatus | Unset = UNSET,
    target_type: TicketsTargetType | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultReviewTicketView | ErrorResponse]:
    """分页查询内容审核工单

     需要当前账号具有 ADMIN 角色。

    Args:
        status (TicketsStatus | Unset):
        target_type (TicketsTargetType | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultReviewTicketView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        status=status,
        target_type=target_type,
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
    status: TicketsStatus | Unset = UNSET,
    target_type: TicketsTargetType | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultReviewTicketView | ErrorResponse | None:
    """分页查询内容审核工单

     需要当前账号具有 ADMIN 角色。

    Args:
        status (TicketsStatus | Unset):
        target_type (TicketsTargetType | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultReviewTicketView | ErrorResponse
    """

    return sync_detailed(
        client=client,
        status=status,
        target_type=target_type,
        page=page,
        size=size,
    ).parsed


async def asyncio_detailed(
    *,
    client: AuthenticatedClient,
    status: TicketsStatus | Unset = UNSET,
    target_type: TicketsTargetType | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultReviewTicketView | ErrorResponse]:
    """分页查询内容审核工单

     需要当前账号具有 ADMIN 角色。

    Args:
        status (TicketsStatus | Unset):
        target_type (TicketsTargetType | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultReviewTicketView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        status=status,
        target_type=target_type,
        page=page,
        size=size,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    *,
    client: AuthenticatedClient,
    status: TicketsStatus | Unset = UNSET,
    target_type: TicketsTargetType | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultReviewTicketView | ErrorResponse | None:
    """分页查询内容审核工单

     需要当前账号具有 ADMIN 角色。

    Args:
        status (TicketsStatus | Unset):
        target_type (TicketsTargetType | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultReviewTicketView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            client=client,
            status=status,
            target_type=target_type,
            page=page,
            size=size,
        )
    ).parsed
