from http import HTTPStatus
from typing import Any
from urllib.parse import quote
from uuid import UUID

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_post_view import ApiResponsePostView
from ...models.error_response import ErrorResponse
from ...models.update_post_files_body import UpdatePostFilesBody
from ...models.update_post_request import UpdatePostRequest
from ...types import UNSET, Response, Unset


def _get_kwargs(
    post_id: UUID,
    *,
    body: UpdatePostRequest | UpdatePostFilesBody | Unset = UNSET,
) -> dict[str, Any]:
    headers: dict[str, Any] = {}

    _kwargs: dict[str, Any] = {
        "method": "put",
        "url": "/posts/{post_id}".format(
            post_id=quote(str(post_id), safe=""),
        ),
    }

    if isinstance(body, UpdatePostRequest):
        _kwargs["json"] = body.to_dict()

        headers["Content-Type"] = "application/json"
    if isinstance(body, UpdatePostFilesBody):
        _kwargs["files"] = body.to_multipart()

    _kwargs["headers"] = headers
    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponsePostView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponsePostView.from_dict(response.json())

        return response_200

    if response.status_code == 401:
        response_401 = ErrorResponse.from_dict(response.json())

        return response_401

    if response.status_code == 413:
        response_413 = ErrorResponse.from_dict(response.json())

        return response_413

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponsePostView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    post_id: UUID,
    *,
    client: AuthenticatedClient,
    body: UpdatePostRequest | UpdatePostFilesBody | Unset = UNSET,
) -> Response[ApiResponsePostView | ErrorResponse]:
    """编辑帖子文案、话题标签与配图

    Args:
        post_id (UUID):
        body (UpdatePostRequest): 帖子编辑字段
        body (UpdatePostFilesBody):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePostView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        post_id=post_id,
        body=body,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    post_id: UUID,
    *,
    client: AuthenticatedClient,
    body: UpdatePostRequest | UpdatePostFilesBody | Unset = UNSET,
) -> ApiResponsePostView | ErrorResponse | None:
    """编辑帖子文案、话题标签与配图

    Args:
        post_id (UUID):
        body (UpdatePostRequest): 帖子编辑字段
        body (UpdatePostFilesBody):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePostView | ErrorResponse
    """

    return sync_detailed(
        post_id=post_id,
        client=client,
        body=body,
    ).parsed


async def asyncio_detailed(
    post_id: UUID,
    *,
    client: AuthenticatedClient,
    body: UpdatePostRequest | UpdatePostFilesBody | Unset = UNSET,
) -> Response[ApiResponsePostView | ErrorResponse]:
    """编辑帖子文案、话题标签与配图

    Args:
        post_id (UUID):
        body (UpdatePostRequest): 帖子编辑字段
        body (UpdatePostFilesBody):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponsePostView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        post_id=post_id,
        body=body,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    post_id: UUID,
    *,
    client: AuthenticatedClient,
    body: UpdatePostRequest | UpdatePostFilesBody | Unset = UNSET,
) -> ApiResponsePostView | ErrorResponse | None:
    """编辑帖子文案、话题标签与配图

    Args:
        post_id (UUID):
        body (UpdatePostRequest): 帖子编辑字段
        body (UpdatePostFilesBody):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponsePostView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            post_id=post_id,
            client=client,
            body=body,
        )
    ).parsed
