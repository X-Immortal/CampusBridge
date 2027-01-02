from http import HTTPStatus
from typing import Any
from uuid import UUID

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_list_content_title_view import (
    ApiResponseListContentTitleView,
)
from ...models.error_response import ErrorResponse
from ...types import UNSET, Response, Unset


def _get_kwargs(
    *,
    task_ids: list[UUID] | Unset = UNSET,
    post_ids: list[UUID] | Unset = UNSET,
    user_ids: list[UUID] | Unset = UNSET,
    reply_ids: list[UUID] | Unset = UNSET,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

    json_task_ids: list[str] | Unset = UNSET
    if not isinstance(task_ids, Unset):
        json_task_ids = []
        for task_ids_item_data in task_ids:
            task_ids_item = str(task_ids_item_data)
            json_task_ids.append(task_ids_item)

    params["taskIds"] = json_task_ids

    json_post_ids: list[str] | Unset = UNSET
    if not isinstance(post_ids, Unset):
        json_post_ids = []
        for post_ids_item_data in post_ids:
            post_ids_item = str(post_ids_item_data)
            json_post_ids.append(post_ids_item)

    params["postIds"] = json_post_ids

    json_user_ids: list[str] | Unset = UNSET
    if not isinstance(user_ids, Unset):
        json_user_ids = []
        for user_ids_item_data in user_ids:
            user_ids_item = str(user_ids_item_data)
            json_user_ids.append(user_ids_item)

    params["userIds"] = json_user_ids

    json_reply_ids: list[str] | Unset = UNSET
    if not isinstance(reply_ids, Unset):
        json_reply_ids = []
        for reply_ids_item_data in reply_ids:
            reply_ids_item = str(reply_ids_item_data)
            json_reply_ids.append(reply_ids_item)

    params["replyIds"] = json_reply_ids

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/content/titles",
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponseListContentTitleView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponseListContentTitleView.from_dict(response.json())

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
) -> Response[ApiResponseListContentTitleView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    *,
    client: AuthenticatedClient,
    task_ids: list[UUID] | Unset = UNSET,
    post_ids: list[UUID] | Unset = UNSET,
    user_ids: list[UUID] | Unset = UNSET,
    reply_ids: list[UUID] | Unset = UNSET,
) -> Response[ApiResponseListContentTitleView | ErrorResponse]:
    """批量查询可见的任务、帖子、同学与回复名称

    Args:
        task_ids (list[UUID] | Unset):
        post_ids (list[UUID] | Unset):
        user_ids (list[UUID] | Unset):
        reply_ids (list[UUID] | Unset):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseListContentTitleView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        task_ids=task_ids,
        post_ids=post_ids,
        user_ids=user_ids,
        reply_ids=reply_ids,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    *,
    client: AuthenticatedClient,
    task_ids: list[UUID] | Unset = UNSET,
    post_ids: list[UUID] | Unset = UNSET,
    user_ids: list[UUID] | Unset = UNSET,
    reply_ids: list[UUID] | Unset = UNSET,
) -> ApiResponseListContentTitleView | ErrorResponse | None:
    """批量查询可见的任务、帖子、同学与回复名称

    Args:
        task_ids (list[UUID] | Unset):
        post_ids (list[UUID] | Unset):
        user_ids (list[UUID] | Unset):
        reply_ids (list[UUID] | Unset):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseListContentTitleView | ErrorResponse
    """

    return sync_detailed(
        client=client,
        task_ids=task_ids,
        post_ids=post_ids,
        user_ids=user_ids,
        reply_ids=reply_ids,
    ).parsed


async def asyncio_detailed(
    *,
    client: AuthenticatedClient,
    task_ids: list[UUID] | Unset = UNSET,
    post_ids: list[UUID] | Unset = UNSET,
    user_ids: list[UUID] | Unset = UNSET,
    reply_ids: list[UUID] | Unset = UNSET,
) -> Response[ApiResponseListContentTitleView | ErrorResponse]:
    """批量查询可见的任务、帖子、同学与回复名称

    Args:
        task_ids (list[UUID] | Unset):
        post_ids (list[UUID] | Unset):
        user_ids (list[UUID] | Unset):
        reply_ids (list[UUID] | Unset):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseListContentTitleView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        task_ids=task_ids,
        post_ids=post_ids,
        user_ids=user_ids,
        reply_ids=reply_ids,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    *,
    client: AuthenticatedClient,
    task_ids: list[UUID] | Unset = UNSET,
    post_ids: list[UUID] | Unset = UNSET,
    user_ids: list[UUID] | Unset = UNSET,
    reply_ids: list[UUID] | Unset = UNSET,
) -> ApiResponseListContentTitleView | ErrorResponse | None:
    """批量查询可见的任务、帖子、同学与回复名称

    Args:
        task_ids (list[UUID] | Unset):
        post_ids (list[UUID] | Unset):
        user_ids (list[UUID] | Unset):
        reply_ids (list[UUID] | Unset):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseListContentTitleView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            client=client,
            task_ids=task_ids,
            post_ids=post_ids,
            user_ids=user_ids,
            reply_ids=reply_ids,
        )
    ).parsed
