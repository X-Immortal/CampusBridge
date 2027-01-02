from http import HTTPStatus
from typing import Any
from uuid import UUID

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_verification_cancelled_view import (
    ApiResponseVerificationCancelledView,
)
from ...models.error_response import ErrorResponse
from ...types import UNSET, Response


def _get_kwargs(
    *,
    verification_id: UUID,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

    json_verification_id = str(verification_id)
    params["verificationId"] = json_verification_id

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "delete",
        "url": "/verifications/current",
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponseVerificationCancelledView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponseVerificationCancelledView.from_dict(response.json())

        return response_200

    if response.status_code == 400:
        response_400 = ErrorResponse.from_dict(response.json())

        return response_400

    if response.status_code == 401:
        response_401 = ErrorResponse.from_dict(response.json())

        return response_401

    if response.status_code == 409:
        response_409 = ErrorResponse.from_dict(response.json())

        return response_409

    if response.status_code == 500:
        response_500 = ErrorResponse.from_dict(response.json())

        return response_500

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponseVerificationCancelledView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    *,
    client: AuthenticatedClient,
    verification_id: UUID,
) -> Response[ApiResponseVerificationCancelledView | ErrorResponse]:
    """撤回本人指定的待审实名申请

    Args:
        verification_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseVerificationCancelledView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        verification_id=verification_id,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    *,
    client: AuthenticatedClient,
    verification_id: UUID,
) -> ApiResponseVerificationCancelledView | ErrorResponse | None:
    """撤回本人指定的待审实名申请

    Args:
        verification_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseVerificationCancelledView | ErrorResponse
    """

    return sync_detailed(
        client=client,
        verification_id=verification_id,
    ).parsed


async def asyncio_detailed(
    *,
    client: AuthenticatedClient,
    verification_id: UUID,
) -> Response[ApiResponseVerificationCancelledView | ErrorResponse]:
    """撤回本人指定的待审实名申请

    Args:
        verification_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseVerificationCancelledView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        verification_id=verification_id,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    *,
    client: AuthenticatedClient,
    verification_id: UUID,
) -> ApiResponseVerificationCancelledView | ErrorResponse | None:
    """撤回本人指定的待审实名申请

    Args:
        verification_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseVerificationCancelledView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            client=client,
            verification_id=verification_id,
        )
    ).parsed
