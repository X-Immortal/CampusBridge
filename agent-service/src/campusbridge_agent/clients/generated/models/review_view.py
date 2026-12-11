from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.review_view_reviewee_role import ReviewViewRevieweeRole
from ..types import UNSET, Unset

T = TypeVar("T", bound="ReviewView")


@_attrs_define
class ReviewView:
    """单次履约评价

    Attributes:
        comment (str | Unset):
        created_at (datetime.datetime | Unset):
        fulfillment_id (int | Unset):
        id (int | Unset):
        rating (int | Unset):
        reviewee_id (int | Unset):
        reviewee_role (ReviewViewRevieweeRole | Unset):
        reviewer_id (int | Unset):
        task_id (int | Unset):
    """

    comment: str | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    fulfillment_id: int | Unset = UNSET
    id: int | Unset = UNSET
    rating: int | Unset = UNSET
    reviewee_id: int | Unset = UNSET
    reviewee_role: ReviewViewRevieweeRole | Unset = UNSET
    reviewer_id: int | Unset = UNSET
    task_id: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        comment = self.comment

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        fulfillment_id = self.fulfillment_id

        id = self.id

        rating = self.rating

        reviewee_id = self.reviewee_id

        reviewee_role: str | Unset = UNSET
        if not isinstance(self.reviewee_role, Unset):
            reviewee_role = self.reviewee_role.value

        reviewer_id = self.reviewer_id

        task_id = self.task_id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if comment is not UNSET:
            field_dict["comment"] = comment
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if fulfillment_id is not UNSET:
            field_dict["fulfillmentId"] = fulfillment_id
        if id is not UNSET:
            field_dict["id"] = id
        if rating is not UNSET:
            field_dict["rating"] = rating
        if reviewee_id is not UNSET:
            field_dict["revieweeId"] = reviewee_id
        if reviewee_role is not UNSET:
            field_dict["revieweeRole"] = reviewee_role
        if reviewer_id is not UNSET:
            field_dict["reviewerId"] = reviewer_id
        if task_id is not UNSET:
            field_dict["taskId"] = task_id

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        comment = d.pop("comment", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        fulfillment_id = d.pop("fulfillmentId", UNSET)

        id = d.pop("id", UNSET)

        rating = d.pop("rating", UNSET)

        reviewee_id = d.pop("revieweeId", UNSET)

        _reviewee_role = d.pop("revieweeRole", UNSET)
        reviewee_role: ReviewViewRevieweeRole | Unset
        if isinstance(_reviewee_role, Unset):
            reviewee_role = UNSET
        else:
            reviewee_role = ReviewViewRevieweeRole(_reviewee_role)

        reviewer_id = d.pop("reviewerId", UNSET)

        task_id = d.pop("taskId", UNSET)

        review_view = cls(
            comment=comment,
            created_at=created_at,
            fulfillment_id=fulfillment_id,
            id=id,
            rating=rating,
            reviewee_id=reviewee_id,
            reviewee_role=reviewee_role,
            reviewer_id=reviewer_id,
            task_id=task_id,
        )

        review_view.additional_properties = d
        return review_view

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
