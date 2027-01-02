from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.task_application_view_status import TaskApplicationViewStatus

T = TypeVar("T", bound="TaskApplicationView")


@_attrs_define
class TaskApplicationView:
    """
    Attributes:
        applicant_id (UUID):
        created_at (datetime.datetime):
        handled_at (datetime.datetime | None):
        id (UUID):
        message (str):
        status (TaskApplicationViewStatus):
        task_id (UUID):
        terms_version (int):
    """

    applicant_id: UUID
    created_at: datetime.datetime
    handled_at: datetime.datetime | None
    id: UUID
    message: str
    status: TaskApplicationViewStatus
    task_id: UUID
    terms_version: int
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        applicant_id = str(self.applicant_id)

        created_at = self.created_at.isoformat()

        handled_at: None | str
        if isinstance(self.handled_at, datetime.datetime):
            handled_at = self.handled_at.isoformat()
        else:
            handled_at = self.handled_at

        id = str(self.id)

        message = self.message

        status = self.status.value

        task_id = str(self.task_id)

        terms_version = self.terms_version

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "applicantId": applicant_id,
                "createdAt": created_at,
                "handledAt": handled_at,
                "id": id,
                "message": message,
                "status": status,
                "taskId": task_id,
                "termsVersion": terms_version,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        applicant_id = UUID(d.pop("applicantId"))

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        def _parse_handled_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                handled_at_type_0 = datetime.datetime.fromisoformat(data)

                return handled_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        handled_at = _parse_handled_at(d.pop("handledAt"))

        id = UUID(d.pop("id"))

        message = d.pop("message")

        status = TaskApplicationViewStatus(d.pop("status"))

        task_id = UUID(d.pop("taskId"))

        terms_version = d.pop("termsVersion")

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
