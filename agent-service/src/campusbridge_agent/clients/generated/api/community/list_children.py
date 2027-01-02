from http import HTTPStatus
from typing import Any
from urllib.parse import quote
from uuid import UUID

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_paged_result_reply_view import (
    ApiResponsePagedResultReplyView,
)
from ...types import UNSET, Response, Unset


def _get_kwargs(
    post_id: UUID,
    root_reply_id: UUID,
    *,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

    params["page"] = page

    params["size"] = size

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/posts/{post_id}/replies/{root_reply_id}/children".format(
            post_id=quote(str(post_id), safe=""),
            root_reply_id=quote(str(root_reply_id), safe=""),
        ),
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponsePagedResultReplyView | None:
    if response.status_code == 200:
        response_200 = ApiResponsePagedResultReplyView.from_dict(response.json())

        return response_200

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponsePagedResultReplyView]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    post_id: UUID,
    root_reply_id: UUID,
    *,
    client: AuthenticatedClient | Client,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultReplyView]:
    """分页读取楼中楼回复

    Args:
        post_id (UUID):
        root_reply_id (UUID):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultReplyView]
    """

    kwargs = _get_kwargs(
        post_id=post_id,
        root_reply_id=root_reply_id,
        page=page,
        size=size,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    post_id: UUID,
    root_reply_id: UUID,
    *,
    client: AuthenticatedClient | Client,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultReplyView | None:
    """分页读取楼中楼回复

    Args:
        post_id (UUID):
        root_reply_id (UUID):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultReplyView
    """

    return sync_detailed(
        post_id=post_id,
        root_reply_id=root_reply_id,
        client=client,
        page=page,
        size=size,
    ).parsed


async def asyncio_detailed(
    post_id: UUID,
    root_reply_id: UUID,
    *,
    client: AuthenticatedClient | Client,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> Response[ApiResponsePagedResultReplyView]:
    """分页读取楼中楼回复

    Args:
        post_id (UUID):
        root_reply_id (UUID):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePagedResultReplyView]
    """

    kwargs = _get_kwargs(
        post_id=post_id,
        root_reply_id=root_reply_id,
        page=page,
        size=size,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    post_id: UUID,
    root_reply_id: UUID,
    *,
    client: AuthenticatedClient | Client,
    page: int | Unset = 1,
    size: int | Unset = 20,
) -> ApiResponsePagedResultReplyView | None:
    """分页读取楼中楼回复

    Args:
        post_id (UUID):
        root_reply_id (UUID):
        page (int | Unset): 页码，从 1 开始 Default: 1.
        size (int | Unset): 每页条数 Default: 20.

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePagedResultReplyView
    """

    return (
        await asyncio_detailed(
            post_id=post_id,
            root_reply_id=root_reply_id,
            client=client,
            page=page,
            size=size,
        )
    ).parsed
