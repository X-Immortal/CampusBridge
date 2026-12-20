from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="CompletionProofView")


@_attrs_define
class CompletionProofView:
    """
    Attributes:
        delivery_deadline (datetime.datetime | Unset):
        description (str | Unset):
        id (int | Unset):
        reject_reason (str | Unset):
        rejected_at (datetime.datetime | Unset):
        submitted_at (datetime.datetime | Unset):
        submitter_id (int | Unset):
        task_id (int | Unset):
    """

    delivery_deadline: datetime.datetime | Unset = UNSET
    description: str | Unset = UNSET
    id: int | Unset = UNSET
    reject_reason: str | Unset = UNSET
    rejected_at: datetime.datetime | Unset = UNSET
    submitted_at: datetime.datetime | Unset = UNSET
    submitter_id: int | Unset = UNSET
    task_id: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        delivery_deadline: str | Unset = UNSET
        if not isinstance(self.delivery_deadline, Unset):
            delivery_deadline = self.delivery_deadline.isoformat()

        description = self.description

        id = self.id

        reject_reason = self.reject_reason

        rejected_at: str | Unset = UNSET
        if not isinstance(self.rejected_at, Unset):
            rejected_at = self.rejected_at.isoformat()

        submitted_at: str | Unset = UNSET
        if not isinstance(self.submitted_at, Unset):
            submitted_at = self.submitted_at.isoformat()

        submitter_id = self.submitter_id

        task_id = self.task_id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if delivery_deadline is not UNSET:
            field_dict["deliveryDeadline"] = delivery_deadline
        if description is not UNSET:
            field_dict["description"] = description
        if id is not UNSET:
            field_dict["id"] = id
        if reject_reason is not UNSET:
            field_dict["rejectReason"] = reject_reason
        if rejected_at is not UNSET:
            field_dict["rejectedAt"] = rejected_at
        if submitted_at is not UNSET:
            field_dict["submittedAt"] = submitted_at
        if submitter_id is not UNSET:
            field_dict["submitterId"] = submitter_id
        if task_id is not UNSET:
            field_dict["taskId"] = task_id

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        _delivery_deadline = d.pop("deliveryDeadline", UNSET)
        delivery_deadline: datetime.datetime | Unset
        if isinstance(_delivery_deadline, Unset):
            delivery_deadline = UNSET
        else:
            delivery_deadline = datetime.datetime.fromisoformat(_delivery_deadline)

        description = d.pop("description", UNSET)

        id = d.pop("id", UNSET)

        reject_reason = d.pop("rejectReason", UNSET)

        _rejected_at = d.pop("rejectedAt", UNSET)
        rejected_at: datetime.datetime | Unset
        if isinstance(_rejected_at, Unset):
            rejected_at = UNSET
        else:
            rejected_at = datetime.datetime.fromisoformat(_rejected_at)

        _submitted_at = d.pop("submittedAt", UNSET)
        submitted_at: datetime.datetime | Unset
        if isinstance(_submitted_at, Unset):
            submitted_at = UNSET
        else:
            submitted_at = datetime.datetime.fromisoformat(_submitted_at)

        submitter_id = d.pop("submitterId", UNSET)

        task_id = d.pop("taskId", UNSET)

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
