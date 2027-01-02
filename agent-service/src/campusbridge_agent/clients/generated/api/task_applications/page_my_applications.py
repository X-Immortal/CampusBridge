from http import HTTPStatus
from typing import Any
from uuid import UUID

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_paged_result_my_task_application_view import (
    ApiResponsePagedResultMyTaskApplicationView,
)
from ...models.error_response import ErrorResponse
from ...models.page_my_applications_sort_by import PageMyApplicationsSortBy
from ...models.page_my_applications_status import PageMyApplicationsStatus
from ...types import UNSET, Response, Unset


def _get_kwargs(
    *,
    status: PageMyApplicationsStatus | Unset = UNSET,
    task_id: UUID | Unset = UNSET,
    keyword: str | Unset = UNSET,
    sort_by: PageMyApplicationsSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

    json_status: str | Unset = UNSET
    if not isinstance(status, Unset):
        json_status = status.value

    params["status"] = json_status

    json_task_id: str | Unset = UNSET
    if not isinstance(task_id, Unset):
        json_task_id = str(task_id)
    params["taskId"] = json_task_id

    params["keyword"] = keyword

    json_sort_by: str | Unset = UNSET
    if not isinstance(sort_by, Unset):
        json_sort_by = sort_by.value

    params["sortBy"] = json_sort_by

    params["page"] = page

    params["size"] = size

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/task-applications/mine/page",
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponsePagedResultMyTaskApplicationView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponsePagedResultMyTaskApplicationView.from_dict(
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
) -> Response[ApiResponsePagedResultMyTaskApplicationView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    *,
    client: AuthenticatedClient,
    status: PageMyApplicationsStatus | Unset = UNSET,
    task_id: UUID | Unset = UNSET,
    keyword: str | Unset = UNSET,
    sort_by: PageMyApplicationsSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultMyTaskApplicationView | ErrorResponse]:
    """分页查询本人接单申请

    Args:
        status (PageMyApplicationsStatus | Unset):
        task_id (UUID | Unset):
        keyword (str | Unset):
        sort_by (PageMyApplicationsSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultMyTaskApplicationView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        status=status,
        task_id=task_id,
        keyword=keyword,
        sort_by=sort_by,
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
    status: PageMyApplicationsStatus | Unset = UNSET,
    task_id: UUID | Unset = UNSET,
    keyword: str | Unset = UNSET,
    sort_by: PageMyApplicationsSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultMyTaskApplicationView | ErrorResponse | None:
    """分页查询本人接单申请

    Args:
        status (PageMyApplicationsStatus | Unset):
        task_id (UUID | Unset):
        keyword (str | Unset):
        sort_by (PageMyApplicationsSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultMyTaskApplicationView | ErrorResponse
    """

    return sync_detailed(
        client=client,
        status=status,
        task_id=task_id,
        keyword=keyword,
        sort_by=sort_by,
        page=page,
        size=size,
    ).parsed


async def asyncio_detailed(
    *,
    client: AuthenticatedClient,
    status: PageMyApplicationsStatus | Unset = UNSET,
    task_id: UUID | Unset = UNSET,
    keyword: str | Unset = UNSET,
    sort_by: PageMyApplicationsSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultMyTaskApplicationView | ErrorResponse]:
    """分页查询本人接单申请

    Args:
        status (PageMyApplicationsStatus | Unset):
        task_id (UUID | Unset):
        keyword (str | Unset):
        sort_by (PageMyApplicationsSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultMyTaskApplicationView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        status=status,
        task_id=task_id,
        keyword=keyword,
        sort_by=sort_by,
        page=page,
        size=size,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    *,
    client: AuthenticatedClient,
    status: PageMyApplicationsStatus | Unset = UNSET,
    task_id: UUID | Unset = UNSET,
    keyword: str | Unset = UNSET,
    sort_by: PageMyApplicationsSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultMyTaskApplicationView | ErrorResponse | None:
    """分页查询本人接单申请

    Args:
        status (PageMyApplicationsStatus | Unset):
        task_id (UUID | Unset):
        keyword (str | Unset):
        sort_by (PageMyApplicationsSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultMyTaskApplicationView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            client=client,
            status=status,
            task_id=task_id,
            keyword=keyword,
            sort_by=sort_by,
            page=page,
            size=size,
        )
    ).parsed
