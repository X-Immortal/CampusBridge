from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.verification_submission_view_status import (
    VerificationSubmissionViewStatus,
)

T = TypeVar("T", bound="VerificationSubmissionView")


@_attrs_define
class VerificationSubmissionView:
    """
    Attributes:
        created_at (datetime.datetime):
        id (UUID):
        status (VerificationSubmissionViewStatus): 实名认证审核状态
        user_id (UUID):
    """

    created_at: datetime.datetime
    id: UUID
    status: VerificationSubmissionViewStatus
    user_id: UUID
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at = self.created_at.isoformat()

        id = str(self.id)

        status = self.status.value

        user_id = str(self.user_id)

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "createdAt": created_at,
                "id": id,
                "status": status,
                "userId": user_id,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        id = UUID(d.pop("id"))

        status = VerificationSubmissionViewStatus(d.pop("status"))

        user_id = UUID(d.pop("userId"))

        verification_submission_view = cls(
            created_at=created_at,
            id=id,
            status=status,
            user_id=user_id,
        )

        verification_submission_view.additional_properties = d
        return verification_submission_view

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
