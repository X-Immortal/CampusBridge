from http import HTTPStatus
from typing import Any

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_paged_result_task_list_item_view import (
    ApiResponsePagedResultTaskListItemView,
)
from ...models.list_tasks_category import ListTasksCategory
from ...models.list_tasks_reward_type import ListTasksRewardType
from ...models.list_tasks_sort_by import ListTasksSortBy
from ...types import UNSET, Response, Unset


def _get_kwargs(
    *,
    keyword: str | Unset = UNSET,
    category: ListTasksCategory | Unset = UNSET,
    campus: str | Unset = UNSET,
    reward_type: ListTasksRewardType | Unset = UNSET,
    requires_proof: bool | Unset = UNSET,
    sort_by: ListTasksSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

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
        "url": "/tasks",
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponsePagedResultTaskListItemView | None:
    if response.status_code == 200:
        response_200 = ApiResponsePagedResultTaskListItemView.from_dict(response.json())

        return response_200

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponsePagedResultTaskListItemView]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    *,
    client: AuthenticatedClient | Client,
    keyword: str | Unset = UNSET,
    category: ListTasksCategory | Unset = UNSET,
    campus: str | Unset = UNSET,
    reward_type: ListTasksRewardType | Unset = UNSET,
    requires_proof: bool | Unset = UNSET,
    sort_by: ListTasksSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultTaskListItemView]:
    """查询公开招募任务

    Args:
        keyword (str | Unset):
        category (ListTasksCategory | Unset): 任务品类
        campus (str | Unset):
        reward_type (ListTasksRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        requires_proof (bool | Unset):
        sort_by (ListTasksSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultTaskListItemView]
    """

    kwargs = _get_kwargs(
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
    client: AuthenticatedClient | Client,
    keyword: str | Unset = UNSET,
    category: ListTasksCategory | Unset = UNSET,
    campus: str | Unset = UNSET,
    reward_type: ListTasksRewardType | Unset = UNSET,
    requires_proof: bool | Unset = UNSET,
    sort_by: ListTasksSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultTaskListItemView | None:
    """查询公开招募任务

    Args:
        keyword (str | Unset):
        category (ListTasksCategory | Unset): 任务品类
        campus (str | Unset):
        reward_type (ListTasksRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        requires_proof (bool | Unset):
        sort_by (ListTasksSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultTaskListItemView
    """

    return sync_detailed(
        client=client,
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
    client: AuthenticatedClient | Client,
    keyword: str | Unset = UNSET,
    category: ListTasksCategory | Unset = UNSET,
    campus: str | Unset = UNSET,
    reward_type: ListTasksRewardType | Unset = UNSET,
    requires_proof: bool | Unset = UNSET,
    sort_by: ListTasksSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultTaskListItemView]:
    """查询公开招募任务

    Args:
        keyword (str | Unset):
        category (ListTasksCategory | Unset): 任务品类
        campus (str | Unset):
        reward_type (ListTasksRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        requires_proof (bool | Unset):
        sort_by (ListTasksSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultTaskListItemView]
    """

    kwargs = _get_kwargs(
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
    client: AuthenticatedClient | Client,
    keyword: str | Unset = UNSET,
    category: ListTasksCategory | Unset = UNSET,
    campus: str | Unset = UNSET,
    reward_type: ListTasksRewardType | Unset = UNSET,
    requires_proof: bool | Unset = UNSET,
    sort_by: ListTasksSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultTaskListItemView | None:
    """查询公开招募任务

    Args:
        keyword (str | Unset):
        category (ListTasksCategory | Unset): 任务品类
        campus (str | Unset):
        reward_type (ListTasksRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        requires_proof (bool | Unset):
        sort_by (ListTasksSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultTaskListItemView
    """

    return (
        await asyncio_detailed(
            client=client,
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
