from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="TaskReputation")


@_attrs_define
class TaskReputation:
    """
    Attributes:
        completed_count (int | Unset):
        positive_rate (float | Unset):
        review_count (int | Unset):
        user_id (int | Unset):
        verified (bool | Unset):
    """

    completed_count: int | Unset = UNSET
    positive_rate: float | Unset = UNSET
    review_count: int | Unset = UNSET
    user_id: int | Unset = UNSET
    verified: bool | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        completed_count = self.completed_count

        positive_rate = self.positive_rate

        review_count = self.review_count

        user_id = self.user_id

        verified = self.verified

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if completed_count is not UNSET:
            field_dict["completedCount"] = completed_count
        if positive_rate is not UNSET:
            field_dict["positiveRate"] = positive_rate
        if review_count is not UNSET:
            field_dict["reviewCount"] = review_count
        if user_id is not UNSET:
            field_dict["userId"] = user_id
        if verified is not UNSET:
            field_dict["verified"] = verified

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        completed_count = d.pop("completedCount", UNSET)

        positive_rate = d.pop("positiveRate", UNSET)

        review_count = d.pop("reviewCount", UNSET)

        user_id = d.pop("userId", UNSET)

        verified = d.pop("verified", UNSET)

        task_reputation = cls(
            completed_count=completed_count,
            positive_rate=positive_rate,
            review_count=review_count,
            user_id=user_id,
            verified=verified,
        )

        task_reputation.additional_properties = d
        return task_reputation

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
