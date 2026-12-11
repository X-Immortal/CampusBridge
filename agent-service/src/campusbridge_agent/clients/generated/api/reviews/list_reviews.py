from http import HTTPStatus
from typing import Any
from urllib.parse import quote

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_list_review_view import ApiResponseListReviewView
from ...models.error_response import ErrorResponse
from ...types import UNSET, Response, Unset


def _get_kwargs(
    task_id: int,
    *,
    fulfillment_id: int | Unset = UNSET,
) -> dict[str, Any]:

    params: dict[str, Any] = {}

    params["fulfillmentId"] = fulfillment_id

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "get",
        "url": "/tasks/{task_id}/reviews".format(
            task_id=quote(str(task_id), safe=""),
        ),
        "params": params,
    }

    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponseListReviewView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponseListReviewView.from_dict(response.json())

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
) -> Response[ApiResponseListReviewView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    task_id: int,
    *,
    client: AuthenticatedClient,
    fulfillment_id: int | Unset = UNSET,
) -> Response[ApiResponseListReviewView | ErrorResponse]:
    """查询任务履约评价

    Args:
        task_id (int):
        fulfillment_id (int | Unset):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseListReviewView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        task_id=task_id,
        fulfillment_id=fulfillment_id,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    task_id: int,
    *,
    client: AuthenticatedClient,
    fulfillment_id: int | Unset = UNSET,
) -> ApiResponseListReviewView | ErrorResponse | None:
    """查询任务履约评价

    Args:
        task_id (int):
        fulfillment_id (int | Unset):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseListReviewView | ErrorResponse
    """

    return sync_detailed(
        task_id=task_id,
        client=client,
        fulfillment_id=fulfillment_id,
    ).parsed


async def asyncio_detailed(
    task_id: int,
    *,
    client: AuthenticatedClient,
    fulfillment_id: int | Unset = UNSET,
) -> Response[ApiResponseListReviewView | ErrorResponse]:
    """查询任务履约评价

    Args:
        task_id (int):
        fulfillment_id (int | Unset):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseListReviewView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        task_id=task_id,
        fulfillment_id=fulfillment_id,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    task_id: int,
    *,
    client: AuthenticatedClient,
    fulfillment_id: int | Unset = UNSET,
) -> ApiResponseListReviewView | ErrorResponse | None:
    """查询任务履约评价

    Args:
        task_id (int):
        fulfillment_id (int | Unset):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseListReviewView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            task_id=task_id,
            client=client,
            fulfillment_id=fulfillment_id,
        )
    ).parsed
