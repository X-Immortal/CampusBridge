from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.verification_review_view_status import VerificationReviewViewStatus

T = TypeVar("T", bound="VerificationReviewView")


@_attrs_define
class VerificationReviewView:
    """
    Attributes:
        id (UUID):
        reviewed_at (datetime.datetime):
        reviewer_id (UUID):
        status (VerificationReviewViewStatus): 实名认证审核状态
    """

    id: UUID
    reviewed_at: datetime.datetime
    reviewer_id: UUID
    status: VerificationReviewViewStatus
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        id = str(self.id)

        reviewed_at = self.reviewed_at.isoformat()

        reviewer_id = str(self.reviewer_id)

        status = self.status.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "id": id,
                "reviewedAt": reviewed_at,
                "reviewerId": reviewer_id,
                "status": status,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        id = UUID(d.pop("id"))

        reviewed_at = datetime.datetime.fromisoformat(d.pop("reviewedAt"))

        reviewer_id = UUID(d.pop("reviewerId"))

        status = VerificationReviewViewStatus(d.pop("status"))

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
