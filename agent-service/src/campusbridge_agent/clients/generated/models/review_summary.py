from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="ReviewSummary")


@_attrs_define
class ReviewSummary:
    """
    Attributes:
        average_rating (float):
        provider_breach_count (int):
        provider_completed_count (int):
        provider_positive_rate (float):
        provider_review_count (int):
        requester_breach_count (int):
        requester_completed_count (int):
        requester_positive_rate (float):
        requester_review_count (int):
    """

    average_rating: float
    provider_breach_count: int
    provider_completed_count: int
    provider_positive_rate: float
    provider_review_count: int
    requester_breach_count: int
    requester_completed_count: int
    requester_positive_rate: float
    requester_review_count: int
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        average_rating = self.average_rating

        provider_breach_count = self.provider_breach_count

        provider_completed_count = self.provider_completed_count

        provider_positive_rate = self.provider_positive_rate

        provider_review_count = self.provider_review_count

        requester_breach_count = self.requester_breach_count

        requester_completed_count = self.requester_completed_count

        requester_positive_rate = self.requester_positive_rate

        requester_review_count = self.requester_review_count

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "averageRating": average_rating,
                "providerBreachCount": provider_breach_count,
                "providerCompletedCount": provider_completed_count,
                "providerPositiveRate": provider_positive_rate,
                "providerReviewCount": provider_review_count,
                "requesterBreachCount": requester_breach_count,
                "requesterCompletedCount": requester_completed_count,
                "requesterPositiveRate": requester_positive_rate,
                "requesterReviewCount": requester_review_count,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        average_rating = d.pop("averageRating")

        provider_breach_count = d.pop("providerBreachCount")

        provider_completed_count = d.pop("providerCompletedCount")

        provider_positive_rate = d.pop("providerPositiveRate")

        provider_review_count = d.pop("providerReviewCount")

        requester_breach_count = d.pop("requesterBreachCount")

        requester_completed_count = d.pop("requesterCompletedCount")

        requester_positive_rate = d.pop("requesterPositiveRate")

        requester_review_count = d.pop("requesterReviewCount")

        review_summary = cls(
            average_rating=average_rating,
            provider_breach_count=provider_breach_count,
            provider_completed_count=provider_completed_count,
            provider_positive_rate=provider_positive_rate,
            provider_review_count=provider_review_count,
            requester_breach_count=requester_breach_count,
            requester_completed_count=requester_completed_count,
            requester_positive_rate=requester_positive_rate,
            requester_review_count=requester_review_count,
        )

        review_summary.additional_properties = d
        return review_summary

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
