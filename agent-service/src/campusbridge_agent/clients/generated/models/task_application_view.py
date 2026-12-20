from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.task_application_view_status import TaskApplicationViewStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="TaskApplicationView")


@_attrs_define
class TaskApplicationView:
    """
    Attributes:
        applicant_id (int | Unset):
        created_at (datetime.datetime | Unset):
        handled_at (datetime.datetime | Unset):
        id (int | Unset):
        message (str | Unset):
        status (TaskApplicationViewStatus | Unset):
        task_id (int | Unset):
        terms_version (int | Unset):
    """

    applicant_id: int | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    handled_at: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    message: str | Unset = UNSET
    status: TaskApplicationViewStatus | Unset = UNSET
    task_id: int | Unset = UNSET
    terms_version: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        applicant_id = self.applicant_id

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        handled_at: str | Unset = UNSET
        if not isinstance(self.handled_at, Unset):
            handled_at = self.handled_at.isoformat()

        id = self.id

        message = self.message

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        task_id = self.task_id

        terms_version = self.terms_version

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if applicant_id is not UNSET:
            field_dict["applicantId"] = applicant_id
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if handled_at is not UNSET:
            field_dict["handledAt"] = handled_at
        if id is not UNSET:
            field_dict["id"] = id
        if message is not UNSET:
            field_dict["message"] = message
        if status is not UNSET:
            field_dict["status"] = status
        if task_id is not UNSET:
            field_dict["taskId"] = task_id
        if terms_version is not UNSET:
            field_dict["termsVersion"] = terms_version

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        applicant_id = d.pop("applicantId", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        _handled_at = d.pop("handledAt", UNSET)
        handled_at: datetime.datetime | Unset
        if isinstance(_handled_at, Unset):
            handled_at = UNSET
        else:
            handled_at = datetime.datetime.fromisoformat(_handled_at)

        id = d.pop("id", UNSET)

        message = d.pop("message", UNSET)

        _status = d.pop("status", UNSET)
        status: TaskApplicationViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = TaskApplicationViewStatus(_status)

        task_id = d.pop("taskId", UNSET)

        terms_version = d.pop("termsVersion", UNSET)

        task_application_view = cls(
            applicant_id=applicant_id,
            created_at=created_at,
            handled_at=handled_at,
            id=id,
            message=message,
            status=status,
            task_id=task_id,
            terms_version=terms_version,
        )

        task_application_view.additional_properties = d
        return task_application_view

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
