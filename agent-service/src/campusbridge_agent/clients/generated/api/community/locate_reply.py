from http import HTTPStatus
from typing import Any
from urllib.parse import quote
from uuid import UUID

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_reply_location import ApiResponseReplyLocation
from ...types import Response


def _get_kwargs(
    post_id: UUID,
    reply_id: UUID,
) -> dict[str, Any]:

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/posts/{post_id}/replies/{reply_id}/location".format(
            post_id=quote(str(post_id), safe=""),
            reply_id=quote(str(reply_id), safe=""),
        ),
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponseReplyLocation | None:
    if response.status_code == 200:
        response_200 = ApiResponseReplyLocation.from_dict(response.json())

        return response_200

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponseReplyLocation]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    post_id: UUID,
    reply_id: UUID,
    *,
    client: AuthenticatedClient | Client,
) -> Response[ApiResponseReplyLocation]:
    """定位公开讨论中的一级回复与楼内回复

    Args:
        post_id (UUID):
        reply_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseReplyLocation]
    """

    kwargs = _get_kwargs(
        post_id=post_id,
        reply_id=reply_id,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    post_id: UUID,
    reply_id: UUID,
    *,
    client: AuthenticatedClient | Client,
) -> ApiResponseReplyLocation | None:
    """定位公开讨论中的一级回复与楼内回复

    Args:
        post_id (UUID):
        reply_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseReplyLocation
    """

    return sync_detailed(
        post_id=post_id,
        reply_id=reply_id,
        client=client,
    ).parsed


async def asyncio_detailed(
    post_id: UUID,
    reply_id: UUID,
    *,
    client: AuthenticatedClient | Client,
) -> Response[ApiResponseReplyLocation]:
    """定位公开讨论中的一级回复与楼内回复

    Args:
        post_id (UUID):
        reply_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseReplyLocation]
    """

    kwargs = _get_kwargs(
        post_id=post_id,
        reply_id=reply_id,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    post_id: UUID,
    reply_id: UUID,
    *,
    client: AuthenticatedClient | Client,
) -> ApiResponseReplyLocation | None:
    """定位公开讨论中的一级回复与楼内回复

    Args:
        post_id (UUID):
        reply_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseReplyLocation
    """

    return (
        await asyncio_detailed(
            post_id=post_id,
            reply_id=reply_id,
            client=client,
        )
    ).parsed
