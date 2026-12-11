from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.verification_submission_view_status import (
    VerificationSubmissionViewStatus,
)
from ..types import UNSET, Unset

T = TypeVar("T", bound="VerificationSubmissionView")


@_attrs_define
class VerificationSubmissionView:
    """
    Attributes:
        created_at (datetime.datetime | Unset):
        id (int | Unset):
        status (VerificationSubmissionViewStatus | Unset): 实名认证审核状态
        user_id (int | Unset):
    """

    created_at: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    status: VerificationSubmissionViewStatus | Unset = UNSET
    user_id: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        id = self.id

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        user_id = self.user_id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if id is not UNSET:
            field_dict["id"] = id
        if status is not UNSET:
            field_dict["status"] = status
        if user_id is not UNSET:
            field_dict["userId"] = user_id

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        id = d.pop("id", UNSET)

        _status = d.pop("status", UNSET)
        status: VerificationSubmissionViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = VerificationSubmissionViewStatus(_status)

        user_id = d.pop("userId", UNSET)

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
