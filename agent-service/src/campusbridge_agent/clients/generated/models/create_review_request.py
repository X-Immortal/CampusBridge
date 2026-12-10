from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="CreateReviewRequest")


@_attrs_define
class CreateReviewRequest:
    """已完成履约的评价字段

    Attributes:
        rating (int):
        comment (str | Unset):
        fulfillment_id (int | Unset):
    """

    rating: int
    comment: str | Unset = UNSET
    fulfillment_id: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        rating = self.rating

        comment = self.comment

        fulfillment_id = self.fulfillment_id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "rating": rating,
            }
        )
        if comment is not UNSET:
            field_dict["comment"] = comment
        if fulfillment_id is not UNSET:
            field_dict["fulfillmentId"] = fulfillment_id

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        rating = d.pop("rating")

        comment = d.pop("comment", UNSET)

        fulfillment_id = d.pop("fulfillmentId", UNSET)

        create_review_request = cls(
            rating=rating,
            comment=comment,
            fulfillment_id=fulfillment_id,
        )

        create_review_request.additional_properties = d
        return create_review_request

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
