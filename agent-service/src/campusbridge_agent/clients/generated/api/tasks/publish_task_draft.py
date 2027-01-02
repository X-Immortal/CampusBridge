from http import HTTPStatus
from typing import Any
from urllib.parse import quote
from uuid import UUID

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_task_view import ApiResponseTaskView
from ...models.create_task_request import CreateTaskRequest
from ...models.error_response import ErrorResponse
from ...types import UNSET, Response


def _get_kwargs(
    draft_id: UUID,
    *,
    body: CreateTaskRequest,
    draft_version: int,
) -> dict[str, Any]:
    headers: dict[str, Any] = {}

    params: dict[str, Any] = {}

    params["draftVersion"] = draft_version

    params = {k: v for k, v in params.items() if v is not UNSET and v is not None}

    _kwargs: dict[str, Any] = {
        "method": "post",
        "url": "/task-drafts/{draft_id}/publish".format(
            draft_id=quote(str(draft_id), safe=""),
        ),
        "params": params,
    }

    _kwargs["json"] = body.to_dict()

    headers["Content-Type"] = "application/json"

    _kwargs["headers"] = headers
    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponseTaskView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponseTaskView.from_dict(response.json())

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

    if response.status_code == 422:
        response_422 = ErrorResponse.from_dict(response.json())

        return response_422

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponseTaskView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    draft_id: UUID,
    *,
    client: AuthenticatedClient,
    body: CreateTaskRequest,
    draft_version: int,
) -> Response[ApiResponseTaskView | ErrorResponse]:
    """发布本人任务草稿

    Args:
        draft_id (UUID):
        draft_version (int):
        body (CreateTaskRequest): 任务发布字段

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseTaskView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        draft_id=draft_id,
        body=body,
        draft_version=draft_version,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    draft_id: UUID,
    *,
    client: AuthenticatedClient,
    body: CreateTaskRequest,
    draft_version: int,
) -> ApiResponseTaskView | ErrorResponse | None:
    """发布本人任务草稿

    Args:
        draft_id (UUID):
        draft_version (int):
        body (CreateTaskRequest): 任务发布字段

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseTaskView | ErrorResponse
    """

    return sync_detailed(
        draft_id=draft_id,
        client=client,
        body=body,
        draft_version=draft_version,
    ).parsed


async def asyncio_detailed(
    draft_id: UUID,
    *,
    client: AuthenticatedClient,
    body: CreateTaskRequest,
    draft_version: int,
) -> Response[ApiResponseTaskView | ErrorResponse]:
    """发布本人任务草稿

    Args:
        draft_id (UUID):
        draft_version (int):
        body (CreateTaskRequest): 任务发布字段

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseTaskView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        draft_id=draft_id,
        body=body,
        draft_version=draft_version,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    draft_id: UUID,
    *,
    client: AuthenticatedClient,
    body: CreateTaskRequest,
    draft_version: int,
) -> ApiResponseTaskView | ErrorResponse | None:
    """发布本人任务草稿

    Args:
        draft_id (UUID):
        draft_version (int):
        body (CreateTaskRequest): 任务发布字段

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseTaskView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            draft_id=draft_id,
            client=client,
            body=body,
            draft_version=draft_version,
        )
    ).parsed
