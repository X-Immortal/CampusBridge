from http import HTTPStatus
from typing import Any

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_paged_result_task_overview_item import (
    ApiResponsePagedResultTaskOverviewItem,
)
from ...models.error_response import ErrorResponse
from ...models.task_overview_section import TaskOverviewSection
from ...types import UNSET, Response, Unset


def _get_kwargs(
    *,
    section: TaskOverviewSection | Unset = TaskOverviewSection.PENDING,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

    json_section: str | Unset = UNSET
    if not isinstance(section, Unset):
        json_section = section.value

    params["section"] = json_section

    params["page"] = page

    params["size"] = size

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/users/me/tasks/overview",
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponsePagedResultTaskOverviewItem | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponsePagedResultTaskOverviewItem.from_dict(response.json())

        return response_200

    if response.status_code == 401:
        response_401 = ErrorResponse.from_dict(response.json())

        return response_401

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponsePagedResultTaskOverviewItem | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    *,
    client: AuthenticatedClient,
    section: TaskOverviewSection | Unset = TaskOverviewSection.PENDING,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultTaskOverviewItem | ErrorResponse]:
    """分页查看本人待处理任务或最近进展

    Args:
        section (TaskOverviewSection | Unset):  Default: TaskOverviewSection.PENDING.
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultTaskOverviewItem | ErrorResponse]
    """

    kwargs = _get_kwargs(
        section=section,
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
    section: TaskOverviewSection | Unset = TaskOverviewSection.PENDING,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultTaskOverviewItem | ErrorResponse | None:
    """分页查看本人待处理任务或最近进展

    Args:
        section (TaskOverviewSection | Unset):  Default: TaskOverviewSection.PENDING.
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultTaskOverviewItem | ErrorResponse
    """

    return sync_detailed(
        client=client,
        section=section,
        page=page,
        size=size,
    ).parsed


async def asyncio_detailed(
    *,
    client: AuthenticatedClient,
    section: TaskOverviewSection | Unset = TaskOverviewSection.PENDING,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultTaskOverviewItem | ErrorResponse]:
    """分页查看本人待处理任务或最近进展

    Args:
        section (TaskOverviewSection | Unset):  Default: TaskOverviewSection.PENDING.
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultTaskOverviewItem | ErrorResponse]
    """

    kwargs = _get_kwargs(
        section=section,
        page=page,
        size=size,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    *,
    client: AuthenticatedClient,
    section: TaskOverviewSection | Unset = TaskOverviewSection.PENDING,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultTaskOverviewItem | ErrorResponse | None:
    """分页查看本人待处理任务或最近进展

    Args:
        section (TaskOverviewSection | Unset):  Default: TaskOverviewSection.PENDING.
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultTaskOverviewItem | ErrorResponse
    """

    return (
        await asyncio_detailed(
            client=client,
            section=section,
            page=page,
            size=size,
        )
    ).parsed
