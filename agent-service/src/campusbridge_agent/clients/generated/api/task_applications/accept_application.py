from http import HTTPStatus
from typing import Any
from urllib.parse import quote
from uuid import UUID

import httpx2

from ... import errors
from ...client import AuthenticatedClient, Client
from ...models.api_response_task_application_view import ApiResponseTaskApplicationView
from ...models.error_response import ErrorResponse
from ...models.task_version_request import TaskVersionRequest
from ...types import Response


def _get_kwargs(
    task_id: UUID,
    application_id: UUID,
    *,
    body: TaskVersionRequest,
) -> dict[str, Any]:
    headers: dict[str, Any] = {}

    _kwargs: dict[str, Any] = {
        "method": "post",
        "url": "/tasks/{task_id}/applications/{application_id}/accept".format(
            task_id=quote(str(task_id), safe=""),
            application_id=quote(str(application_id), safe=""),
        ),
    }

    _kwargs["json"] = body.to_dict()

    headers["Content-Type"] = "application/json"

    _kwargs["headers"] = headers
    return _kwargs


def _parse_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> ApiResponseTaskApplicationView | ErrorResponse | None:
    if response.status_code == 200:
        response_200 = ApiResponseTaskApplicationView.from_dict(response.json())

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

    if client.raise_on_unexpected_status:
        raise errors.UnexpectedStatus(response.status_code, response.content)
    else:
        return None


def _build_response(
    *, client: AuthenticatedClient | Client, response: httpx2.Response
) -> Response[ApiResponseTaskApplicationView | ErrorResponse]:
    return Response(
        status_code=HTTPStatus(response.status_code),
        content=response.content,
        headers=response.headers,
        parsed=_parse_response(client=client, response=response),
    )


def sync_detailed(
    task_id: UUID,
    application_id: UUID,
    *,
    client: AuthenticatedClient,
    body: TaskVersionRequest,
) -> Response[ApiResponseTaskApplicationView | ErrorResponse]:
    """选定任务接单者

    Args:
        task_id (UUID):
        application_id (UUID):
        body (TaskVersionRequest):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseTaskApplicationView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        task_id=task_id,
        application_id=application_id,
        body=body,
    )

    response = client.get_httpx_client().request(
        **kwargs,
    )

    return _build_response(client=client, response=response)


def sync(
    task_id: UUID,
    application_id: UUID,
    *,
    client: AuthenticatedClient,
    body: TaskVersionRequest,
) -> ApiResponseTaskApplicationView | ErrorResponse | None:
    """选定任务接单者

    Args:
        task_id (UUID):
        application_id (UUID):
        body (TaskVersionRequest):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseTaskApplicationView | ErrorResponse
    """

    return sync_detailed(
        task_id=task_id,
        application_id=application_id,
        client=client,
        body=body,
    ).parsed


async def asyncio_detailed(
    task_id: UUID,
    application_id: UUID,
    *,
    client: AuthenticatedClient,
    body: TaskVersionRequest,
) -> Response[ApiResponseTaskApplicationView | ErrorResponse]:
    """选定任务接单者

    Args:
        task_id (UUID):
        application_id (UUID):
        body (TaskVersionRequest):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        Response[ApiResponseTaskApplicationView | ErrorResponse]
    """

    kwargs = _get_kwargs(
        task_id=task_id,
        application_id=application_id,
        body=body,
    )

    response = await client.get_async_httpx_client().request(**kwargs)

    return _build_response(client=client, response=response)


async def asyncio(
    task_id: UUID,
    application_id: UUID,
    *,
    client: AuthenticatedClient,
    body: TaskVersionRequest,
) -> ApiResponseTaskApplicationView | ErrorResponse | None:
    """选定任务接单者

    Args:
        task_id (UUID):
        application_id (UUID):
        body (TaskVersionRequest):

    Raises:
        errors.UnexpectedStatus: If the server returns an undocumented status code and Client.raise_on_unexpected_status is True.
        httpx2.TimeoutException: If the request takes longer than Client.timeout.

    Returns:
        ApiResponseTaskApplicationView | ErrorResponse
    """

    return (
        await asyncio_detailed(
            task_id=task_id,
            application_id=application_id,
            client=client,
            body=body,
        )
    ).parsed
