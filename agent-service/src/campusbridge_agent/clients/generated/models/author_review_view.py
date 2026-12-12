from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.author_review_view_status import AuthorReviewViewStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="AuthorReviewView")


@_attrs_define
class AuthorReviewView:
    """
    Attributes:
        decision_note (str | Unset):
        handled_at (datetime.datetime | Unset):
        status (AuthorReviewViewStatus | Unset):
    """

    decision_note: str | Unset = UNSET
    handled_at: datetime.datetime | Unset = UNSET
    status: AuthorReviewViewStatus | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        decision_note = self.decision_note

        handled_at: str | Unset = UNSET
        if not isinstance(self.handled_at, Unset):
            handled_at = self.handled_at.isoformat()

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if decision_note is not UNSET:
            field_dict["decisionNote"] = decision_note
        if handled_at is not UNSET:
            field_dict["handledAt"] = handled_at
        if status is not UNSET:
            field_dict["status"] = status

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        decision_note = d.pop("decisionNote", UNSET)

        _handled_at = d.pop("handledAt", UNSET)
        handled_at: datetime.datetime | Unset
        if isinstance(_handled_at, Unset):
            handled_at = UNSET
        else:
            handled_at = datetime.datetime.fromisoformat(_handled_at)

        _status = d.pop("status", UNSET)
        status: AuthorReviewViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = AuthorReviewViewStatus(_status)

        author_review_view = cls(
            decision_note=decision_note,
            handled_at=handled_at,
            status=status,
        )

        author_review_view.additional_properties = d
        return author_review_view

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
