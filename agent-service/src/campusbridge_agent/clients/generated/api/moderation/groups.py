from http import HTTPStatus
from typing import Any

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_paged_result_report_group import (
    ApiResponsePagedResultReportGroup,
)
from ...models.error_response import ErrorResponse
from ...models.groups_status import GroupsStatus
from ...models.groups_target_type import GroupsTargetType
from ...types import UNSET, Response, Unset


def _get_kwargs(
    *,
    status: GroupsStatus | Unset = UNSET,
    target_type: GroupsTargetType | Unset = UNSET,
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
        "url": "/admin/reports/targets",
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponsePagedResultReportGroup | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponsePagedResultReportGroup.from_dict(response.json())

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
) -> Response[ApiResponsePagedResultReportGroup | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    *,
    client: AuthenticatedClient,
    status: GroupsStatus | Unset = UNSET,
    target_type: GroupsTargetType | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultReportGroup | ErrorResponse]:
    """按目标聚合查询举报

     需要当前账号具有 ADMIN 角色。

    Args:
        status (GroupsStatus | Unset): 举报的处理状态
        target_type (GroupsTargetType | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultReportGroup | ErrorResponse]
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
    status: GroupsStatus | Unset = UNSET,
    target_type: GroupsTargetType | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultReportGroup | ErrorResponse | None:
    """按目标聚合查询举报

     需要当前账号具有 ADMIN 角色。

    Args:
        status (GroupsStatus | Unset): 举报的处理状态
        target_type (GroupsTargetType | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultReportGroup | ErrorResponse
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
    status: GroupsStatus | Unset = UNSET,
    target_type: GroupsTargetType | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultReportGroup | ErrorResponse]:
    """按目标聚合查询举报

     需要当前账号具有 ADMIN 角色。

    Args:
        status (GroupsStatus | Unset): 举报的处理状态
        target_type (GroupsTargetType | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultReportGroup | ErrorResponse]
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
    status: GroupsStatus | Unset = UNSET,
    target_type: GroupsTargetType | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultReportGroup | ErrorResponse | None:
    """按目标聚合查询举报

     需要当前账号具有 ADMIN 角色。

    Args:
        status (GroupsStatus | Unset): 举报的处理状态
        target_type (GroupsTargetType | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultReportGroup | ErrorResponse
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
