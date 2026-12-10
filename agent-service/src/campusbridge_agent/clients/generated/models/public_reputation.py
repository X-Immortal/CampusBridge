from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.public_reputation_credit_level import PublicReputationCreditLevel
from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.review_summary import ReviewSummary


T = TypeVar("T", bound="PublicReputation")


@_attrs_define
class PublicReputation:
    """
    Attributes:
        credit_level (PublicReputationCreditLevel | Unset): 由信用分确定的信用档位
        credit_score (int | Unset):
        review_summary (ReviewSummary | Unset):
        user_id (int | Unset):
        verified (bool | Unset):
    """

    credit_level: PublicReputationCreditLevel | Unset = UNSET
    credit_score: int | Unset = UNSET
    review_summary: ReviewSummary | Unset = UNSET
    user_id: int | Unset = UNSET
    verified: bool | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        credit_level: str | Unset = UNSET
        if not isinstance(self.credit_level, Unset):
            credit_level = self.credit_level.value

        credit_score = self.credit_score

        review_summary: dict[str, Any] | Unset = UNSET
        if not isinstance(self.review_summary, Unset):
            review_summary = self.review_summary.to_dict()

        user_id = self.user_id

        verified = self.verified

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if credit_level is not UNSET:
            field_dict["creditLevel"] = credit_level
        if credit_score is not UNSET:
            field_dict["creditScore"] = credit_score
        if review_summary is not UNSET:
            field_dict["reviewSummary"] = review_summary
        if user_id is not UNSET:
            field_dict["userId"] = user_id
        if verified is not UNSET:
            field_dict["verified"] = verified

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.review_summary import ReviewSummary

        d = dict(src_dict)
        _credit_level = d.pop("creditLevel", UNSET)
        credit_level: PublicReputationCreditLevel | Unset
        if isinstance(_credit_level, Unset):
            credit_level = UNSET
        else:
            credit_level = PublicReputationCreditLevel(_credit_level)

        credit_score = d.pop("creditScore", UNSET)

        _review_summary = d.pop("reviewSummary", UNSET)
        review_summary: ReviewSummary | Unset
        if isinstance(_review_summary, Unset):
            review_summary = UNSET
        else:
            review_summary = ReviewSummary.from_dict(_review_summary)

        user_id = d.pop("userId", UNSET)

        verified = d.pop("verified", UNSET)

        public_reputation = cls(
            credit_level=credit_level,
            credit_score=credit_score,
            review_summary=review_summary,
            user_id=user_id,
            verified=verified,
        )

        public_reputation.additional_properties = d
        return public_reputation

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
