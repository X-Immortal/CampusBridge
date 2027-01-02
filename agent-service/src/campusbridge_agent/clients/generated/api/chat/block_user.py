from http import HTTPStatus
from typing import Any
from urllib.parse import quote
from uuid import UUID

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_block_status_view import ApiResponseBlockStatusView
from ...models.error_response import ErrorResponse
from ...types import Response


def _get_kwargs(
    blocked_user_id: UUID,
) -> dict[str, Any]:

    _kwargs: dict[str, Any] = {
        "method": "post",
        "url": "/blocks/{blocked_user_id}".format(
            blocked_user_id=quote(str(blocked_user_id), safe=""),
        ),
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponseBlockStatusView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponseBlockStatusView.from_dict(response.json())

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
) -> Response[ApiResponseBlockStatusView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    blocked_user_id: UUID,
    *,
    client: AuthenticatedClient,
) -> Response[ApiResponseBlockStatusView | ErrorResponse]:
    """拉黑用户

    Args:
        blocked_user_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseBlockStatusView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        blocked_user_id=blocked_user_id,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    blocked_user_id: UUID,
    *,
    client: AuthenticatedClient,
) -> ApiResponseBlockStatusView | ErrorResponse | None:
    """拉黑用户

    Args:
        blocked_user_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseBlockStatusView | ErrorResponse
    """

    return sync_detailed(
        blocked_user_id=blocked_user_id,
        client=client,
    ).parsed


async def asyncio_detailed(
    blocked_user_id: UUID,
    *,
    client: AuthenticatedClient,
) -> Response[ApiResponseBlockStatusView | ErrorResponse]:
    """拉黑用户

    Args:
        blocked_user_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseBlockStatusView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        blocked_user_id=blocked_user_id,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    blocked_user_id: UUID,
    *,
    client: AuthenticatedClient,
) -> ApiResponseBlockStatusView | ErrorResponse | None:
    """拉黑用户

    Args:
        blocked_user_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseBlockStatusView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            blocked_user_id=blocked_user_id,
            client=client,
        )
    ).parsed
