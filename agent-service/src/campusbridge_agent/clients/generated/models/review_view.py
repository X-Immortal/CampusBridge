from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.review_view_reviewee_role import ReviewViewRevieweeRole

T = TypeVar("T", bound="ReviewView")


@_attrs_define
class ReviewView:
    """任务评价

    Attributes:
        comment (None | str):
        created_at (datetime.datetime):
        id (UUID):
        rating (int):
        reviewee_id (UUID):
        reviewee_role (ReviewViewRevieweeRole):
        reviewer_id (UUID):
        task_id (UUID):
    """

    comment: None | str
    created_at: datetime.datetime
    id: UUID
    rating: int
    reviewee_id: UUID
    reviewee_role: ReviewViewRevieweeRole
    reviewer_id: UUID
    task_id: UUID
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        comment: None | str
        comment = self.comment

        created_at = self.created_at.isoformat()

        id = str(self.id)

        rating = self.rating

        reviewee_id = str(self.reviewee_id)

        reviewee_role = self.reviewee_role.value

        reviewer_id = str(self.reviewer_id)

        task_id = str(self.task_id)

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "comment": comment,
                "createdAt": created_at,
                "id": id,
                "rating": rating,
                "revieweeId": reviewee_id,
                "revieweeRole": reviewee_role,
                "reviewerId": reviewer_id,
                "taskId": task_id,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)

        def _parse_comment(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        comment = _parse_comment(d.pop("comment"))

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        id = UUID(d.pop("id"))

        rating = d.pop("rating")

        reviewee_id = UUID(d.pop("revieweeId"))

        reviewee_role = ReviewViewRevieweeRole(d.pop("revieweeRole"))

        reviewer_id = UUID(d.pop("reviewerId"))

        task_id = UUID(d.pop("taskId"))

        review_view = cls(
            comment=comment,
            created_at=created_at,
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
