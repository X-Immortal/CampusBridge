from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="TaskReputation")


@_attrs_define
class TaskReputation:
    """
    Attributes:
        completed_count (int):
        positive_rate (float):
        review_count (int):
        user_id (UUID):
        verified (bool):
    """

    completed_count: int
    positive_rate: float
    review_count: int
    user_id: UUID
    verified: bool
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        completed_count = self.completed_count

        positive_rate = self.positive_rate

        review_count = self.review_count

        user_id = str(self.user_id)

        verified = self.verified

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "completedCount": completed_count,
                "positiveRate": positive_rate,
                "reviewCount": review_count,
                "userId": user_id,
                "verified": verified,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        completed_count = d.pop("completedCount")

        positive_rate = d.pop("positiveRate")

        review_count = d.pop("reviewCount")

        user_id = UUID(d.pop("userId"))

        verified = d.pop("verified")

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
