from http import HTTPStatus
from typing import Any

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_paged_result_task_list_item_view import (
    ApiResponsePagedResultTaskListItemView,
)
from ...models.error_response import ErrorResponse
from ...models.list_my_tasks_category import ListMyTasksCategory
from ...models.list_my_tasks_reward_type import ListMyTasksRewardType
from ...models.list_my_tasks_role import ListMyTasksRole
from ...models.list_my_tasks_sort_by import ListMyTasksSortBy
from ...models.list_my_tasks_status import ListMyTasksStatus
from ...types import UNSET, Response, Unset


def _get_kwargs(
    *,
    status: ListMyTasksStatus | Unset = UNSET,
    role: ListMyTasksRole | Unset = UNSET,
    keyword: str | Unset = UNSET,
    category: ListMyTasksCategory | Unset = UNSET,
    campus: str | Unset = UNSET,
    reward_type: ListMyTasksRewardType | Unset = UNSET,
    requires_proof: bool | Unset = UNSET,
    sort_by: ListMyTasksSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

    json_status: str | Unset = UNSET
    if not isinstance(status, Unset):
        json_status = status.value

    params["status"] = json_status

    json_role: str | Unset = UNSET
    if not isinstance(role, Unset):
        json_role = role.value

    params["role"] = json_role

    params["keyword"] = keyword

    json_category: str | Unset = UNSET
    if not isinstance(category, Unset):
        json_category = category.value

    params["category"] = json_category

    params["campus"] = campus

    json_reward_type: str | Unset = UNSET
    if not isinstance(reward_type, Unset):
        json_reward_type = reward_type.value

    params["rewardType"] = json_reward_type

    params["requiresProof"] = requires_proof

    json_sort_by: str | Unset = UNSET
    if not isinstance(sort_by, Unset):
        json_sort_by = sort_by.value

    params["sortBy"] = json_sort_by

    params["page"] = page

    params["size"] = size

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/users/me/tasks",
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponsePagedResultTaskListItemView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponsePagedResultTaskListItemView.from_dict(response.json())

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
) -> Response[ApiResponsePagedResultTaskListItemView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    *,
    client: AuthenticatedClient,
    status: ListMyTasksStatus | Unset = UNSET,
    role: ListMyTasksRole | Unset = UNSET,
    keyword: str | Unset = UNSET,
    category: ListMyTasksCategory | Unset = UNSET,
    campus: str | Unset = UNSET,
    reward_type: ListMyTasksRewardType | Unset = UNSET,
    requires_proof: bool | Unset = UNSET,
    sort_by: ListMyTasksSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultTaskListItemView | ErrorResponse]:
    """查询个人任务工作台

    Args:
        status (ListMyTasksStatus | Unset): 任务发布与招募状态
        role (ListMyTasksRole | Unset):
        keyword (str | Unset):
        category (ListMyTasksCategory | Unset): 任务品类
        campus (str | Unset):
        reward_type (ListMyTasksRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        requires_proof (bool | Unset):
        sort_by (ListMyTasksSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultTaskListItemView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        status=status,
        role=role,
        keyword=keyword,
        category=category,
        campus=campus,
        reward_type=reward_type,
        requires_proof=requires_proof,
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
    status: ListMyTasksStatus | Unset = UNSET,
    role: ListMyTasksRole | Unset = UNSET,
    keyword: str | Unset = UNSET,
    category: ListMyTasksCategory | Unset = UNSET,
    campus: str | Unset = UNSET,
    reward_type: ListMyTasksRewardType | Unset = UNSET,
    requires_proof: bool | Unset = UNSET,
    sort_by: ListMyTasksSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultTaskListItemView | ErrorResponse | None:
    """查询个人任务工作台

    Args:
        status (ListMyTasksStatus | Unset): 任务发布与招募状态
        role (ListMyTasksRole | Unset):
        keyword (str | Unset):
        category (ListMyTasksCategory | Unset): 任务品类
        campus (str | Unset):
        reward_type (ListMyTasksRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        requires_proof (bool | Unset):
        sort_by (ListMyTasksSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultTaskListItemView | ErrorResponse
    """

    return sync_detailed(
        client=client,
        status=status,
        role=role,
        keyword=keyword,
        category=category,
        campus=campus,
        reward_type=reward_type,
        requires_proof=requires_proof,
        sort_by=sort_by,
        page=page,
        size=size,
    ).parsed


async def asyncio_detailed(
    *,
    client: AuthenticatedClient,
    status: ListMyTasksStatus | Unset = UNSET,
    role: ListMyTasksRole | Unset = UNSET,
    keyword: str | Unset = UNSET,
    category: ListMyTasksCategory | Unset = UNSET,
    campus: str | Unset = UNSET,
    reward_type: ListMyTasksRewardType | Unset = UNSET,
    requires_proof: bool | Unset = UNSET,
    sort_by: ListMyTasksSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultTaskListItemView | ErrorResponse]:
    """查询个人任务工作台

    Args:
        status (ListMyTasksStatus | Unset): 任务发布与招募状态
        role (ListMyTasksRole | Unset):
        keyword (str | Unset):
        category (ListMyTasksCategory | Unset): 任务品类
        campus (str | Unset):
        reward_type (ListMyTasksRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        requires_proof (bool | Unset):
        sort_by (ListMyTasksSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultTaskListItemView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        status=status,
        role=role,
        keyword=keyword,
        category=category,
        campus=campus,
        reward_type=reward_type,
        requires_proof=requires_proof,
        sort_by=sort_by,
        page=page,
        size=size,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    *,
    client: AuthenticatedClient,
    status: ListMyTasksStatus | Unset = UNSET,
    role: ListMyTasksRole | Unset = UNSET,
    keyword: str | Unset = UNSET,
    category: ListMyTasksCategory | Unset = UNSET,
    campus: str | Unset = UNSET,
    reward_type: ListMyTasksRewardType | Unset = UNSET,
    requires_proof: bool | Unset = UNSET,
    sort_by: ListMyTasksSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultTaskListItemView | ErrorResponse | None:
    """查询个人任务工作台

    Args:
        status (ListMyTasksStatus | Unset): 任务发布与招募状态
        role (ListMyTasksRole | Unset):
        keyword (str | Unset):
        category (ListMyTasksCategory | Unset): 任务品类
        campus (str | Unset):
        reward_type (ListMyTasksRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        requires_proof (bool | Unset):
        sort_by (ListMyTasksSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultTaskListItemView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            client=client,
            status=status,
            role=role,
            keyword=keyword,
            category=category,
            campus=campus,
            reward_type=reward_type,
            requires_proof=requires_proof,
            sort_by=sort_by,
            page=page,
            size=size,
        )
    ).parsed
