from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.public_review_view_reviewee_role import PublicReviewViewRevieweeRole

T = TypeVar("T", bound="PublicReviewView")


@_attrs_define
class PublicReviewView:
    """
    Attributes:
        comment (None | str):
        created_at (datetime.datetime):
        id (UUID):
        rating (int):
        reviewee_role (PublicReviewViewRevieweeRole):
        reviewer_avatar_url (None | str):
        reviewer_id (UUID):
        reviewer_nickname (str):
        reviewer_verified (bool):
        task_id (UUID):
        task_title (str):
    """

    comment: None | str
    created_at: datetime.datetime
    id: UUID
    rating: int
    reviewee_role: PublicReviewViewRevieweeRole
    reviewer_avatar_url: None | str
    reviewer_id: UUID
    reviewer_nickname: str
    reviewer_verified: bool
    task_id: UUID
    task_title: str
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        comment: None | str
        comment = self.comment

        created_at = self.created_at.isoformat()

        id = str(self.id)

        rating = self.rating

        reviewee_role = self.reviewee_role.value

        reviewer_avatar_url: None | str
        reviewer_avatar_url = self.reviewer_avatar_url

        reviewer_id = str(self.reviewer_id)

        reviewer_nickname = self.reviewer_nickname

        reviewer_verified = self.reviewer_verified

        task_id = str(self.task_id)

        task_title = self.task_title

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "comment": comment,
                "createdAt": created_at,
                "id": id,
                "rating": rating,
                "revieweeRole": reviewee_role,
                "reviewerAvatarUrl": reviewer_avatar_url,
                "reviewerId": reviewer_id,
                "reviewerNickname": reviewer_nickname,
                "reviewerVerified": reviewer_verified,
                "taskId": task_id,
                "taskTitle": task_title,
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

        reviewee_role = PublicReviewViewRevieweeRole(d.pop("revieweeRole"))

        def _parse_reviewer_avatar_url(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        reviewer_avatar_url = _parse_reviewer_avatar_url(d.pop("reviewerAvatarUrl"))

        reviewer_id = UUID(d.pop("reviewerId"))

        reviewer_nickname = d.pop("reviewerNickname")

        reviewer_verified = d.pop("reviewerVerified")

        task_id = UUID(d.pop("taskId"))

        task_title = d.pop("taskTitle")

        public_review_view = cls(
            comment=comment,
            created_at=created_at,
            id=id,
            rating=rating,
            reviewee_role=reviewee_role,
            reviewer_avatar_url=reviewer_avatar_url,
            reviewer_id=reviewer_id,
            reviewer_nickname=reviewer_nickname,
            reviewer_verified=reviewer_verified,
            task_id=task_id,
            task_title=task_title,
        )

        public_review_view.additional_properties = d
        return public_review_view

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
