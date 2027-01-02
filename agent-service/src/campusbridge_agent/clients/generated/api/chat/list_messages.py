from http import HTTPStatus
from typing import Any
from urllib.parse import quote
from uuid import UUID

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_message_page import ApiResponseMessagePage
from ...models.error_response import ErrorResponse
from ...types import UNSET, Response, Unset


def _get_kwargs(
    conversation_id: UUID,
    *,
    before_sequence: int | Unset = UNSET,
    after_sequence: int | Unset = UNSET,
    size: int | Unset = UNSET,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

    params["beforeSequence"] = before_sequence

    params["afterSequence"] = after_sequence

    params["size"] = size

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/conversations/{conversation_id}/messages".format(
            conversation_id=quote(str(conversation_id), safe=""),
        ),
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponseMessagePage | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponseMessagePage.from_dict(response.json())

        return response_200

    if response.status_code == 400:
        response_400 = ErrorResponse.from_dict(response.json())

        return response_400

    if response.status_code == 401:
        response_401 = ErrorResponse.from_dict(response.json())

        return response_401

    if response.status_code == 403:
        response_403 = ErrorResponse.from_dict(response.json())

        return response_403

    if response.status_code == 404:
        response_404 = ErrorResponse.from_dict(response.json())

        return response_404

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponseMessagePage | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    conversation_id: UUID,
    *,
    client: AuthenticatedClient,
    before_sequence: int | Unset = UNSET,
    after_sequence: int | Unset = UNSET,
    size: int | Unset = UNSET,
) -> Response[ApiResponseMessagePage | ErrorResponse]:
    """按游标查询会话消息

    Args:
        conversation_id (UUID):
        before_sequence (int | Unset): 向前翻页的会话内消息序号，不包含该条消息
        after_sequence (int | Unset): 补拉该序号之后的消息，0 表示从首条开始
        size (int | Unset):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseMessagePage | ErrorResponse]
    """

    kwargs = _get_kwargs(
        conversation_id=conversation_id,
        before_sequence=before_sequence,
        after_sequence=after_sequence,
        size=size,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    conversation_id: UUID,
    *,
    client: AuthenticatedClient,
    before_sequence: int | Unset = UNSET,
    after_sequence: int | Unset = UNSET,
    size: int | Unset = UNSET,
) -> ApiResponseMessagePage | ErrorResponse | None:
    """按游标查询会话消息

    Args:
        conversation_id (UUID):
        before_sequence (int | Unset): 向前翻页的会话内消息序号，不包含该条消息
        after_sequence (int | Unset): 补拉该序号之后的消息，0 表示从首条开始
        size (int | Unset):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseMessagePage | ErrorResponse
    """

    return sync_detailed(
        conversation_id=conversation_id,
        client=client,
        before_sequence=before_sequence,
        after_sequence=after_sequence,
        size=size,
    ).parsed


async def asyncio_detailed(
    conversation_id: UUID,
    *,
    client: AuthenticatedClient,
    before_sequence: int | Unset = UNSET,
    after_sequence: int | Unset = UNSET,
    size: int | Unset = UNSET,
) -> Response[ApiResponseMessagePage | ErrorResponse]:
    """按游标查询会话消息

    Args:
        conversation_id (UUID):
        before_sequence (int | Unset): 向前翻页的会话内消息序号，不包含该条消息
        after_sequence (int | Unset): 补拉该序号之后的消息，0 表示从首条开始
        size (int | Unset):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseMessagePage | ErrorResponse]
    """

    kwargs = _get_kwargs(
        conversation_id=conversation_id,
        before_sequence=before_sequence,
        after_sequence=after_sequence,
        size=size,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    conversation_id: UUID,
    *,
    client: AuthenticatedClient,
    before_sequence: int | Unset = UNSET,
    after_sequence: int | Unset = UNSET,
    size: int | Unset = UNSET,
) -> ApiResponseMessagePage | ErrorResponse | None:
    """按游标查询会话消息

    Args:
        conversation_id (UUID):
        before_sequence (int | Unset): 向前翻页的会话内消息序号，不包含该条消息
        after_sequence (int | Unset): 补拉该序号之后的消息，0 表示从首条开始
        size (int | Unset):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseMessagePage | ErrorResponse
    """

    return (
        await asyncio_detailed(
            conversation_id=conversation_id,
            client=client,
            before_sequence=before_sequence,
            after_sequence=after_sequence,
            size=size,
        )
    ).parsed
