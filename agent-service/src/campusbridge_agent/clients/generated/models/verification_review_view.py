from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.verification_review_view_status import VerificationReviewViewStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="VerificationReviewView")


@_attrs_define
class VerificationReviewView:
    """
    Attributes:
        id (int | Unset):
        reviewed_at (datetime.datetime | Unset):
        reviewer_id (int | Unset):
        status (VerificationReviewViewStatus | Unset): 实名认证审核状态
    """

    id: int | Unset = UNSET
    reviewed_at: datetime.datetime | Unset = UNSET
    reviewer_id: int | Unset = UNSET
    status: VerificationReviewViewStatus | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        id = self.id

        reviewed_at: str | Unset = UNSET
        if not isinstance(self.reviewed_at, Unset):
            reviewed_at = self.reviewed_at.isoformat()

        reviewer_id = self.reviewer_id

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if id is not UNSET:
            field_dict["id"] = id
        if reviewed_at is not UNSET:
            field_dict["reviewedAt"] = reviewed_at
        if reviewer_id is not UNSET:
            field_dict["reviewerId"] = reviewer_id
        if status is not UNSET:
            field_dict["status"] = status

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        id = d.pop("id", UNSET)

        _reviewed_at = d.pop("reviewedAt", UNSET)
        reviewed_at: datetime.datetime | Unset
        if isinstance(_reviewed_at, Unset):
            reviewed_at = UNSET
        else:
            reviewed_at = datetime.datetime.fromisoformat(_reviewed_at)

        reviewer_id = d.pop("reviewerId", UNSET)

        _status = d.pop("status", UNSET)
        status: VerificationReviewViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = VerificationReviewViewStatus(_status)

        verification_review_view = cls(
            id=id,
            reviewed_at=reviewed_at,
            reviewer_id=reviewer_id,
            status=status,
        )

        verification_review_view.additional_properties = d
        return verification_review_view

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
