from http import HTTPStatus
from typing import Any

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_paged_result_content_item_view import (
    ApiResponsePagedResultContentItemView,
)
from ...models.error_response import ErrorResponse
from ...models.list_content_campus import ListContentCampus
from ...models.list_content_category import ListContentCategory
from ...models.list_content_item_types_item import ListContentItemTypesItem
from ...models.list_content_reward_type import ListContentRewardType
from ...models.list_content_sort_by import ListContentSortBy
from ...types import UNSET, Response, Unset


def _get_kwargs(
    *,
    keyword: str | Unset = UNSET,
    tag: str | Unset = UNSET,
    item_types: list[ListContentItemTypesItem] | Unset = UNSET,
    following_only: bool | Unset = UNSET,
    category: ListContentCategory | Unset = UNSET,
    campus: ListContentCampus | Unset = UNSET,
    reward_type: ListContentRewardType | Unset = UNSET,
    sort_by: ListContentSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

    params["keyword"] = keyword

    params["tag"] = tag

    json_item_types: list[str] | Unset = UNSET
    if not isinstance(item_types, Unset):
        json_item_types = []
        for item_types_item_data in item_types:
            item_types_item = item_types_item_data.value
            json_item_types.append(item_types_item)

    params["itemTypes"] = json_item_types

    params["followingOnly"] = following_only

    json_category: str | Unset = UNSET
    if not isinstance(category, Unset):
        json_category = category.value

    params["category"] = json_category

    json_campus: str | Unset = UNSET
    if not isinstance(campus, Unset):
        json_campus = campus.value

    params["campus"] = json_campus

    json_reward_type: str | Unset = UNSET
    if not isinstance(reward_type, Unset):
        json_reward_type = reward_type.value

    params["rewardType"] = json_reward_type

    json_sort_by: str | Unset = UNSET
    if not isinstance(sort_by, Unset):
        json_sort_by = sort_by.value

    params["sortBy"] = json_sort_by

    params["page"] = page

    params["size"] = size

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/content",
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponsePagedResultContentItemView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponsePagedResultContentItemView.from_dict(response.json())

        return response_200

    if response.status_code == 400:
        response_400 = ErrorResponse.from_dict(response.json())

        return response_400

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponsePagedResultContentItemView | ErrorResponse]:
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
    tag: str | Unset = UNSET,
    item_types: list[ListContentItemTypesItem] | Unset = UNSET,
    following_only: bool | Unset = UNSET,
    category: ListContentCategory | Unset = UNSET,
    campus: ListContentCampus | Unset = UNSET,
    reward_type: ListContentRewardType | Unset = UNSET,
    sort_by: ListContentSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultContentItemView | ErrorResponse]:
    """查询公开帖子与招募任务

    Args:
        keyword (str | Unset):
        tag (str | Unset): 按完整话题标签筛选，仅匹配帖子
        item_types (list[ListContentItemTypesItem] | Unset):
        following_only (bool | Unset): 只看已关注用户发布的内容，需要登录
        category (ListContentCategory | Unset): 任务品类
        campus (ListContentCampus | Unset): 按任务所在校区筛选；设置后只返回任务条目
        reward_type (ListContentRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        sort_by (ListContentSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultContentItemView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        keyword=keyword,
        tag=tag,
        item_types=item_types,
        following_only=following_only,
        category=category,
        campus=campus,
        reward_type=reward_type,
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
    tag: str | Unset = UNSET,
    item_types: list[ListContentItemTypesItem] | Unset = UNSET,
    following_only: bool | Unset = UNSET,
    category: ListContentCategory | Unset = UNSET,
    campus: ListContentCampus | Unset = UNSET,
    reward_type: ListContentRewardType | Unset = UNSET,
    sort_by: ListContentSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultContentItemView | ErrorResponse | None:
    """查询公开帖子与招募任务

    Args:
        keyword (str | Unset):
        tag (str | Unset): 按完整话题标签筛选，仅匹配帖子
        item_types (list[ListContentItemTypesItem] | Unset):
        following_only (bool | Unset): 只看已关注用户发布的内容，需要登录
        category (ListContentCategory | Unset): 任务品类
        campus (ListContentCampus | Unset): 按任务所在校区筛选；设置后只返回任务条目
        reward_type (ListContentRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        sort_by (ListContentSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultContentItemView | ErrorResponse
    """

    return sync_detailed(
        client=client,
        keyword=keyword,
        tag=tag,
        item_types=item_types,
        following_only=following_only,
        category=category,
        campus=campus,
        reward_type=reward_type,
        sort_by=sort_by,
        page=page,
        size=size,
    ).parsed


async def asyncio_detailed(
    *,
    client: AuthenticatedClient | Client,
    keyword: str | Unset = UNSET,
    tag: str | Unset = UNSET,
    item_types: list[ListContentItemTypesItem] | Unset = UNSET,
    following_only: bool | Unset = UNSET,
    category: ListContentCategory | Unset = UNSET,
    campus: ListContentCampus | Unset = UNSET,
    reward_type: ListContentRewardType | Unset = UNSET,
    sort_by: ListContentSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultContentItemView | ErrorResponse]:
    """查询公开帖子与招募任务

    Args:
        keyword (str | Unset):
        tag (str | Unset): 按完整话题标签筛选，仅匹配帖子
        item_types (list[ListContentItemTypesItem] | Unset):
        following_only (bool | Unset): 只看已关注用户发布的内容，需要登录
        category (ListContentCategory | Unset): 任务品类
        campus (ListContentCampus | Unset): 按任务所在校区筛选；设置后只返回任务条目
        reward_type (ListContentRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        sort_by (ListContentSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultContentItemView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        keyword=keyword,
        tag=tag,
        item_types=item_types,
        following_only=following_only,
        category=category,
        campus=campus,
        reward_type=reward_type,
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
    tag: str | Unset = UNSET,
    item_types: list[ListContentItemTypesItem] | Unset = UNSET,
    following_only: bool | Unset = UNSET,
    category: ListContentCategory | Unset = UNSET,
    campus: ListContentCampus | Unset = UNSET,
    reward_type: ListContentRewardType | Unset = UNSET,
    sort_by: ListContentSortBy | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultContentItemView | ErrorResponse | None:
    """查询公开帖子与招募任务

    Args:
        keyword (str | Unset):
        tag (str | Unset): 按完整话题标签筛选，仅匹配帖子
        item_types (list[ListContentItemTypesItem] | Unset):
        following_only (bool | Unset): 只看已关注用户发布的内容，需要登录
        category (ListContentCategory | Unset): 任务品类
        campus (ListContentCampus | Unset): 按任务所在校区筛选；设置后只返回任务条目
        reward_type (ListContentRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        sort_by (ListContentSortBy | Unset):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultContentItemView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            client=client,
            keyword=keyword,
            tag=tag,
            item_types=item_types,
            following_only=following_only,
            category=category,
            campus=campus,
            reward_type=reward_type,
            sort_by=sort_by,
            page=page,
            size=size,
        )
    ).parsed
