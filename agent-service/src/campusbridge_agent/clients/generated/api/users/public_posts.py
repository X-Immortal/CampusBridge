from http import HTTPStatus
from typing import Any
from urllib.parse import quote
from uuid import UUID

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_paged_result_post_view import ApiResponsePagedResultPostView
from ...models.public_posts_status import PublicPostsStatus
from ...types import UNSET, Response, Unset


def _get_kwargs(
    user_id: UUID,
    *,
    keyword: str | Unset = UNSET,
    tag: str | Unset = UNSET,
    status: PublicPostsStatus | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

    params["keyword"] = keyword

    params["tag"] = tag

    json_status: str | Unset = UNSET
    if not isinstance(status, Unset):
        json_status = status.value

    params["status"] = json_status

    params["page"] = page

    params["size"] = size

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/users/{user_id}/posts".format(
            user_id=quote(str(user_id), safe=""),
        ),
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponsePagedResultPostView | None:
    if response.status_code == 200:
        response_200 = ApiResponsePagedResultPostView.from_dict(response.json())

        return response_200

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponsePagedResultPostView]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    user_id: UUID,
    *,
    client: AuthenticatedClient | Client,
    keyword: str | Unset = UNSET,
    tag: str | Unset = UNSET,
    status: PublicPostsStatus | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultPostView]:
    """分页查询用户公开帖子

    Args:
        user_id (UUID):
        keyword (str | Unset):
        tag (str | Unset): 按完整话题标签筛选
        status (PublicPostsStatus | Unset): 帖子可见性与状态
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultPostView]
    """

    kwargs = _get_kwargs(
        user_id=user_id,
        keyword=keyword,
        tag=tag,
        status=status,
        page=page,
        size=size,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    user_id: UUID,
    *,
    client: AuthenticatedClient | Client,
    keyword: str | Unset = UNSET,
    tag: str | Unset = UNSET,
    status: PublicPostsStatus | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultPostView | None:
    """分页查询用户公开帖子

    Args:
        user_id (UUID):
        keyword (str | Unset):
        tag (str | Unset): 按完整话题标签筛选
        status (PublicPostsStatus | Unset): 帖子可见性与状态
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultPostView
    """

    return sync_detailed(
        user_id=user_id,
        client=client,
        keyword=keyword,
        tag=tag,
        status=status,
        page=page,
        size=size,
    ).parsed


async def asyncio_detailed(
    user_id: UUID,
    *,
    client: AuthenticatedClient | Client,
    keyword: str | Unset = UNSET,
    tag: str | Unset = UNSET,
    status: PublicPostsStatus | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultPostView]:
    """分页查询用户公开帖子

    Args:
        user_id (UUID):
        keyword (str | Unset):
        tag (str | Unset): 按完整话题标签筛选
        status (PublicPostsStatus | Unset): 帖子可见性与状态
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultPostView]
    """

    kwargs = _get_kwargs(
        user_id=user_id,
        keyword=keyword,
        tag=tag,
        status=status,
        page=page,
        size=size,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    user_id: UUID,
    *,
    client: AuthenticatedClient | Client,
    keyword: str | Unset = UNSET,
    tag: str | Unset = UNSET,
    status: PublicPostsStatus | Unset = UNSET,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultPostView | None:
    """分页查询用户公开帖子

    Args:
        user_id (UUID):
        keyword (str | Unset):
        tag (str | Unset): 按完整话题标签筛选
        status (PublicPostsStatus | Unset): 帖子可见性与状态
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultPostView
    """

    return (
        await asyncio_detailed(
            user_id=user_id,
            client=client,
            keyword=keyword,
            tag=tag,
            status=status,
            page=page,
            size=size,
        )
    ).parsed
