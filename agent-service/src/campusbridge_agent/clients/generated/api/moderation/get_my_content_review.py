from http import HTTPStatus
from typing import Any
from urllib.parse import quote
from uuid import UUID

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_author_review_view import ApiResponseAuthorReviewView
from ...models.error_response import ErrorResponse
from ...models.get_my_content_review_target_type import GetMyContentReviewTargetType
from ...types import Response


def _get_kwargs(
    target_type: GetMyContentReviewTargetType,
    target_id: UUID,
) -> dict[str, Any]:

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/users/me/content-reviews/{target_type}/{target_id}".format(
            target_type=quote(str(target_type), safe=""),
            target_id=quote(str(target_id), safe=""),
        ),
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponseAuthorReviewView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponseAuthorReviewView.from_dict(response.json())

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
) -> Response[ApiResponseAuthorReviewView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    target_type: GetMyContentReviewTargetType,
    target_id: UUID,
    *,
    client: AuthenticatedClient,
) -> Response[ApiResponseAuthorReviewView | ErrorResponse]:
    """查看本人任务或帖子的最近一次审核结果

    Args:
        target_type (GetMyContentReviewTargetType):
        target_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseAuthorReviewView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        target_type=target_type,
        target_id=target_id,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    target_type: GetMyContentReviewTargetType,
    target_id: UUID,
    *,
    client: AuthenticatedClient,
) -> ApiResponseAuthorReviewView | ErrorResponse | None:
    """查看本人任务或帖子的最近一次审核结果

    Args:
        target_type (GetMyContentReviewTargetType):
        target_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseAuthorReviewView | ErrorResponse
    """

    return sync_detailed(
        target_type=target_type,
        target_id=target_id,
        client=client,
    ).parsed


async def asyncio_detailed(
    target_type: GetMyContentReviewTargetType,
    target_id: UUID,
    *,
    client: AuthenticatedClient,
) -> Response[ApiResponseAuthorReviewView | ErrorResponse]:
    """查看本人任务或帖子的最近一次审核结果

    Args:
        target_type (GetMyContentReviewTargetType):
        target_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseAuthorReviewView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        target_type=target_type,
        target_id=target_id,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    target_type: GetMyContentReviewTargetType,
    target_id: UUID,
    *,
    client: AuthenticatedClient,
) -> ApiResponseAuthorReviewView | ErrorResponse | None:
    """查看本人任务或帖子的最近一次审核结果

    Args:
        target_type (GetMyContentReviewTargetType):
        target_id (UUID):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseAuthorReviewView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            target_type=target_type,
            target_id=target_id,
            client=client,
        )
    ).parsed
