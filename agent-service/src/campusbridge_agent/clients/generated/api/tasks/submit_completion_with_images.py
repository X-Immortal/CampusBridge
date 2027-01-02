from http import HTTPStatus
from typing import Any
from urllib.parse import quote
from uuid import UUID

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_completion_proof_view import ApiResponseCompletionProofView
from ...models.error_response import ErrorResponse
from ...models.submit_completion_request import SubmitCompletionRequest
from ...models.submit_completion_with_images_files_body import (
    SubmitCompletionWithImagesFilesBody,
)
from ...types import UNSET, Response, Unset


def _get_kwargs(
    task_id: UUID,
    *,
    body: SubmitCompletionRequest | SubmitCompletionWithImagesFilesBody | Unset = UNSET,
) -> dict[str, Any]:
    headers: dict[str, Any] = {}

    _kwargs: dict[str, Any] = {
        "method": "post",
        "url": "/tasks/{task_id}/completion".format(
            task_id=quote(str(task_id), safe=""),
        ),
    }

    if isinstance(body, SubmitCompletionRequest):
        _kwargs["json"] = body.to_dict()

        headers["Content-Type"] = "application/json"
    if isinstance(body, SubmitCompletionWithImagesFilesBody):
        _kwargs["files"] = body.to_multipart()

    _kwargs["headers"] = headers
    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponseCompletionProofView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponseCompletionProofView.from_dict(response.json())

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

    if response.status_code == 409:
        response_409 = ErrorResponse.from_dict(response.json())

        return response_409

    if response.status_code == 413:
        response_413 = ErrorResponse.from_dict(response.json())

        return response_413

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponseCompletionProofView | ErrorResponse]:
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
    body: SubmitCompletionRequest | SubmitCompletionWithImagesFilesBody | Unset = UNSET,
) -> Response[ApiResponseCompletionProofView | ErrorResponse]:
    """提交文字完成凭证

    Args:
        task_id (UUID):
        body (SubmitCompletionRequest):
        body (SubmitCompletionWithImagesFilesBody):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseCompletionProofView | ErrorResponse]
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
    body: SubmitCompletionRequest | SubmitCompletionWithImagesFilesBody | Unset = UNSET,
) -> ApiResponseCompletionProofView | ErrorResponse | None:
    """提交文字完成凭证

    Args:
        task_id (UUID):
        body (SubmitCompletionRequest):
        body (SubmitCompletionWithImagesFilesBody):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseCompletionProofView | ErrorResponse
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
    body: SubmitCompletionRequest | SubmitCompletionWithImagesFilesBody | Unset = UNSET,
) -> Response[ApiResponseCompletionProofView | ErrorResponse]:
    """提交文字完成凭证

    Args:
        task_id (UUID):
        body (SubmitCompletionRequest):
        body (SubmitCompletionWithImagesFilesBody):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseCompletionProofView | ErrorResponse]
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
    body: SubmitCompletionRequest | SubmitCompletionWithImagesFilesBody | Unset = UNSET,
) -> ApiResponseCompletionProofView | ErrorResponse | None:
    """提交文字完成凭证

    Args:
        task_id (UUID):
        body (SubmitCompletionRequest):
        body (SubmitCompletionWithImagesFilesBody):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseCompletionProofView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            task_id=task_id,
            client=client,
            body=body,
        )
    ).parsed
