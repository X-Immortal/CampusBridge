from http import HTTPStatus
from typing import Any
from urllib.parse import quote
from uuid import UUID

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_task_dispute_view import ApiResponseTaskDisputeView
from ...models.error_response import ErrorResponse
from ...models.open_dispute_request import OpenDisputeRequest
from ...models.open_with_images_files_body import OpenWithImagesFilesBody
from ...types import UNSET, Response, Unset


def _get_kwargs(
    task_id: UUID,
    *,
    body: OpenDisputeRequest | OpenWithImagesFilesBody | Unset = UNSET,
) -> dict[str, Any]:
    headers: dict[str, Any] = {}

    _kwargs: dict[str, Any] = {
        "method": "post",
        "url": "/tasks/{task_id}/disputes".format(
            task_id=quote(str(task_id), safe=""),
        ),
    }

    if isinstance(body, OpenDisputeRequest):
        _kwargs["json"] = body.to_dict()

        headers["Content-Type"] = "application/json"
    if isinstance(body, OpenWithImagesFilesBody):
        _kwargs["files"] = body.to_multipart()

    _kwargs["headers"] = headers
    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponseTaskDisputeView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponseTaskDisputeView.from_dict(response.json())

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
) -> Response[ApiResponseTaskDisputeView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    task_id: UUID,
    *,
    client: AuthenticatedClient,
    body: OpenDisputeRequest | OpenWithImagesFilesBody | Unset = UNSET,
) -> Response[ApiResponseTaskDisputeView | ErrorResponse]:
    """发起履约争议

    Args:
        task_id (UUID):
        body (OpenDisputeRequest): 发起履约争议的原因
        body (OpenWithImagesFilesBody):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseTaskDisputeView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        task_id=task_id,
        body=body,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    task_id: UUID,
    *,
    client: AuthenticatedClient,
    body: OpenDisputeRequest | OpenWithImagesFilesBody | Unset = UNSET,
) -> ApiResponseTaskDisputeView | ErrorResponse | None:
    """发起履约争议

    Args:
        task_id (UUID):
        body (OpenDisputeRequest): 发起履约争议的原因
        body (OpenWithImagesFilesBody):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseTaskDisputeView | ErrorResponse
    """

    return sync_detailed(
        task_id=task_id,
        client=client,
        body=body,
    ).parsed


async def asyncio_detailed(
    task_id: UUID,
    *,
    client: AuthenticatedClient,
    body: OpenDisputeRequest | OpenWithImagesFilesBody | Unset = UNSET,
) -> Response[ApiResponseTaskDisputeView | ErrorResponse]:
    """发起履约争议

    Args:
        task_id (UUID):
        body (OpenDisputeRequest): 发起履约争议的原因
        body (OpenWithImagesFilesBody):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseTaskDisputeView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        task_id=task_id,
        body=body,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    task_id: UUID,
    *,
    client: AuthenticatedClient,
    body: OpenDisputeRequest | OpenWithImagesFilesBody | Unset = UNSET,
) -> ApiResponseTaskDisputeView | ErrorResponse | None:
    """发起履约争议

    Args:
        task_id (UUID):
        body (OpenDisputeRequest): 发起履约争议的原因
        body (OpenWithImagesFilesBody):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseTaskDisputeView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            task_id=task_id,
            client=client,
            body=body,
        )
    ).parsed
