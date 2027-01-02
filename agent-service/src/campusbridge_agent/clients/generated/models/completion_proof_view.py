from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="CompletionProofView")


@_attrs_define
class CompletionProofView:
    """
    Attributes:
        delivery_deadline (datetime.datetime):
        description (str):
        id (UUID):
        reject_reason (None | str):
        rejected_at (datetime.datetime | None):
        submitted_at (datetime.datetime):
        submitter_id (UUID):
        task_id (UUID):
    """

    delivery_deadline: datetime.datetime
    description: str
    id: UUID
    reject_reason: None | str
    rejected_at: datetime.datetime | None
    submitted_at: datetime.datetime
    submitter_id: UUID
    task_id: UUID
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        delivery_deadline = self.delivery_deadline.isoformat()

        description = self.description

        id = str(self.id)

        reject_reason: None | str
        reject_reason = self.reject_reason

        rejected_at: None | str
        if isinstance(self.rejected_at, datetime.datetime):
            rejected_at = self.rejected_at.isoformat()
        else:
            rejected_at = self.rejected_at

        submitted_at = self.submitted_at.isoformat()

        submitter_id = str(self.submitter_id)

        task_id = str(self.task_id)

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "deliveryDeadline": delivery_deadline,
                "description": description,
                "id": id,
                "rejectReason": reject_reason,
                "rejectedAt": rejected_at,
                "submittedAt": submitted_at,
                "submitterId": submitter_id,
                "taskId": task_id,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        delivery_deadline = datetime.datetime.fromisoformat(d.pop("deliveryDeadline"))

        description = d.pop("description")

        id = UUID(d.pop("id"))

        def _parse_reject_reason(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        reject_reason = _parse_reject_reason(d.pop("rejectReason"))

        def _parse_rejected_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                rejected_at_type_0 = datetime.datetime.fromisoformat(data)

                return rejected_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        rejected_at = _parse_rejected_at(d.pop("rejectedAt"))

        submitted_at = datetime.datetime.fromisoformat(d.pop("submittedAt"))

        submitter_id = UUID(d.pop("submitterId"))

        task_id = UUID(d.pop("taskId"))

        completion_proof_view = cls(
            delivery_deadline=delivery_deadline,
            description=description,
            id=id,
            reject_reason=reject_reason,
            rejected_at=rejected_at,
            submitted_at=submitted_at,
            submitter_id=submitter_id,
            task_id=task_id,
        )

        completion_proof_view.additional_properties = d
        return completion_proof_view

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
