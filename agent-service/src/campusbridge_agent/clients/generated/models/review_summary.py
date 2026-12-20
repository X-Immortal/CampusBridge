from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="ReviewSummary")


@_attrs_define
class ReviewSummary:
    """
    Attributes:
        average_rating (float | Unset):
        provider_breach_count (int | Unset):
        provider_completed_count (int | Unset):
        provider_positive_rate (float | Unset):
        provider_review_count (int | Unset):
        requester_breach_count (int | Unset):
        requester_completed_count (int | Unset):
        requester_positive_rate (float | Unset):
        requester_review_count (int | Unset):
    """

    average_rating: float | Unset = UNSET
    provider_breach_count: int | Unset = UNSET
    provider_completed_count: int | Unset = UNSET
    provider_positive_rate: float | Unset = UNSET
    provider_review_count: int | Unset = UNSET
    requester_breach_count: int | Unset = UNSET
    requester_completed_count: int | Unset = UNSET
    requester_positive_rate: float | Unset = UNSET
    requester_review_count: int | Unset = UNSET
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
        field_dict.update({})
        if average_rating is not UNSET:
            field_dict["averageRating"] = average_rating
        if provider_breach_count is not UNSET:
            field_dict["providerBreachCount"] = provider_breach_count
        if provider_completed_count is not UNSET:
            field_dict["providerCompletedCount"] = provider_completed_count
        if provider_positive_rate is not UNSET:
            field_dict["providerPositiveRate"] = provider_positive_rate
        if provider_review_count is not UNSET:
            field_dict["providerReviewCount"] = provider_review_count
        if requester_breach_count is not UNSET:
            field_dict["requesterBreachCount"] = requester_breach_count
        if requester_completed_count is not UNSET:
            field_dict["requesterCompletedCount"] = requester_completed_count
        if requester_positive_rate is not UNSET:
            field_dict["requesterPositiveRate"] = requester_positive_rate
        if requester_review_count is not UNSET:
            field_dict["requesterReviewCount"] = requester_review_count

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        average_rating = d.pop("averageRating", UNSET)

        provider_breach_count = d.pop("providerBreachCount", UNSET)

        provider_completed_count = d.pop("providerCompletedCount", UNSET)

        provider_positive_rate = d.pop("providerPositiveRate", UNSET)

        provider_review_count = d.pop("providerReviewCount", UNSET)

        requester_breach_count = d.pop("requesterBreachCount", UNSET)

        requester_completed_count = d.pop("requesterCompletedCount", UNSET)

        requester_positive_rate = d.pop("requesterPositiveRate", UNSET)

        requester_review_count = d.pop("requesterReviewCount", UNSET)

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
