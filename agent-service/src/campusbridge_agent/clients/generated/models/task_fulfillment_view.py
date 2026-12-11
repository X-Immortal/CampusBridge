from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.task_fulfillment_view_status import TaskFulfillmentViewStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="TaskFulfillmentView")


@_attrs_define
class TaskFulfillmentView:
    """
    Attributes:
        accepted_at (datetime.datetime | Unset):
        closed_at (datetime.datetime | Unset):
        completed_at (datetime.datetime | Unset):
        confirmation_timeout_reminded_at (datetime.datetime | Unset):
        id (int | Unset):
        provider_id (int | Unset):
        provider_name (str | Unset):
        requester_id (int | Unset):
        requester_name (str | Unset):
        status (TaskFulfillmentViewStatus | Unset): 单次履约状态
        submitted_at (datetime.datetime | Unset):
        task_id (int | Unset):
        updated_at (datetime.datetime | Unset):
        withdraw_reason (str | Unset):
    """

    accepted_at: datetime.datetime | Unset = UNSET
    closed_at: datetime.datetime | Unset = UNSET
    completed_at: datetime.datetime | Unset = UNSET
    confirmation_timeout_reminded_at: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    provider_id: int | Unset = UNSET
    provider_name: str | Unset = UNSET
    requester_id: int | Unset = UNSET
    requester_name: str | Unset = UNSET
    status: TaskFulfillmentViewStatus | Unset = UNSET
    submitted_at: datetime.datetime | Unset = UNSET
    task_id: int | Unset = UNSET
    updated_at: datetime.datetime | Unset = UNSET
    withdraw_reason: str | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        accepted_at: str | Unset = UNSET
        if not isinstance(self.accepted_at, Unset):
            accepted_at = self.accepted_at.isoformat()

        closed_at: str | Unset = UNSET
        if not isinstance(self.closed_at, Unset):
            closed_at = self.closed_at.isoformat()

        completed_at: str | Unset = UNSET
        if not isinstance(self.completed_at, Unset):
            completed_at = self.completed_at.isoformat()

        confirmation_timeout_reminded_at: str | Unset = UNSET
        if not isinstance(self.confirmation_timeout_reminded_at, Unset):
            confirmation_timeout_reminded_at = (
                self.confirmation_timeout_reminded_at.isoformat()
            )

        id = self.id

        provider_id = self.provider_id

        provider_name = self.provider_name

        requester_id = self.requester_id

        requester_name = self.requester_name

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        submitted_at: str | Unset = UNSET
        if not isinstance(self.submitted_at, Unset):
            submitted_at = self.submitted_at.isoformat()

        task_id = self.task_id

        updated_at: str | Unset = UNSET
        if not isinstance(self.updated_at, Unset):
            updated_at = self.updated_at.isoformat()

        withdraw_reason = self.withdraw_reason

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if accepted_at is not UNSET:
            field_dict["acceptedAt"] = accepted_at
        if closed_at is not UNSET:
            field_dict["closedAt"] = closed_at
        if completed_at is not UNSET:
            field_dict["completedAt"] = completed_at
        if confirmation_timeout_reminded_at is not UNSET:
            field_dict["confirmationTimeoutRemindedAt"] = (
                confirmation_timeout_reminded_at
            )
        if id is not UNSET:
            field_dict["id"] = id
        if provider_id is not UNSET:
            field_dict["providerId"] = provider_id
        if provider_name is not UNSET:
            field_dict["providerName"] = provider_name
        if requester_id is not UNSET:
            field_dict["requesterId"] = requester_id
        if requester_name is not UNSET:
            field_dict["requesterName"] = requester_name
        if status is not UNSET:
            field_dict["status"] = status
        if submitted_at is not UNSET:
            field_dict["submittedAt"] = submitted_at
        if task_id is not UNSET:
            field_dict["taskId"] = task_id
        if updated_at is not UNSET:
            field_dict["updatedAt"] = updated_at
        if withdraw_reason is not UNSET:
            field_dict["withdrawReason"] = withdraw_reason

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        _accepted_at = d.pop("acceptedAt", UNSET)
        accepted_at: datetime.datetime | Unset
        if isinstance(_accepted_at, Unset):
            accepted_at = UNSET
        else:
            accepted_at = datetime.datetime.fromisoformat(_accepted_at)

        _closed_at = d.pop("closedAt", UNSET)
        closed_at: datetime.datetime | Unset
        if isinstance(_closed_at, Unset):
            closed_at = UNSET
        else:
            closed_at = datetime.datetime.fromisoformat(_closed_at)

        _completed_at = d.pop("completedAt", UNSET)
        completed_at: datetime.datetime | Unset
        if isinstance(_completed_at, Unset):
            completed_at = UNSET
        else:
            completed_at = datetime.datetime.fromisoformat(_completed_at)

        _confirmation_timeout_reminded_at = d.pop(
            "confirmationTimeoutRemindedAt", UNSET
        )
        confirmation_timeout_reminded_at: datetime.datetime | Unset
        if isinstance(_confirmation_timeout_reminded_at, Unset):
            confirmation_timeout_reminded_at = UNSET
        else:
            confirmation_timeout_reminded_at = datetime.datetime.fromisoformat(
                _confirmation_timeout_reminded_at
            )

        id = d.pop("id", UNSET)

        provider_id = d.pop("providerId", UNSET)

        provider_name = d.pop("providerName", UNSET)

        requester_id = d.pop("requesterId", UNSET)

        requester_name = d.pop("requesterName", UNSET)

        _status = d.pop("status", UNSET)
        status: TaskFulfillmentViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = TaskFulfillmentViewStatus(_status)

        _submitted_at = d.pop("submittedAt", UNSET)
        submitted_at: datetime.datetime | Unset
        if isinstance(_submitted_at, Unset):
            submitted_at = UNSET
        else:
            submitted_at = datetime.datetime.fromisoformat(_submitted_at)

        task_id = d.pop("taskId", UNSET)

        _updated_at = d.pop("updatedAt", UNSET)
        updated_at: datetime.datetime | Unset
        if isinstance(_updated_at, Unset):
            updated_at = UNSET
        else:
            updated_at = datetime.datetime.fromisoformat(_updated_at)

        withdraw_reason = d.pop("withdrawReason", UNSET)

        task_fulfillment_view = cls(
            accepted_at=accepted_at,
            closed_at=closed_at,
            completed_at=completed_at,
            confirmation_timeout_reminded_at=confirmation_timeout_reminded_at,
            id=id,
            provider_id=provider_id,
            provider_name=provider_name,
            requester_id=requester_id,
            requester_name=requester_name,
            status=status,
            submitted_at=submitted_at,
            task_id=task_id,
            updated_at=updated_at,
            withdraw_reason=withdraw_reason,
        )

        task_fulfillment_view.additional_properties = d
        return task_fulfillment_view

    @property
    def additional_keys(self) -> list[str]:
        return list(self.additional_properties.keys())

    def __getitem__(self, key: str) -> Any:
        return self.additional_properties[key]

    def __setitem__(self, key: str, value: Any) -> None:
        self.additional_properties[key] = value

    def __delitem__(self, key: str) -> None:
        del self.additional_properties[key]

    def __contains__(self, key: str) -> bool:
        return key in self.additional_properties
