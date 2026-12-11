from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.public_review_view_reviewee_role import PublicReviewViewRevieweeRole
from ..types import UNSET, Unset

T = TypeVar("T", bound="PublicReviewView")


@_attrs_define
class PublicReviewView:
    """
    Attributes:
        comment (str | Unset):
        created_at (datetime.datetime | Unset):
        id (int | Unset):
        rating (int | Unset):
        reviewee_role (PublicReviewViewRevieweeRole | Unset):
        reviewer_avatar_url (str | Unset):
        reviewer_id (int | Unset):
        reviewer_nickname (str | Unset):
        reviewer_verified (bool | Unset):
        task_id (int | Unset):
        task_title (str | Unset):
    """

    comment: str | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    rating: int | Unset = UNSET
    reviewee_role: PublicReviewViewRevieweeRole | Unset = UNSET
    reviewer_avatar_url: str | Unset = UNSET
    reviewer_id: int | Unset = UNSET
    reviewer_nickname: str | Unset = UNSET
    reviewer_verified: bool | Unset = UNSET
    task_id: int | Unset = UNSET
    task_title: str | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        comment = self.comment

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        id = self.id

        rating = self.rating

        reviewee_role: str | Unset = UNSET
        if not isinstance(self.reviewee_role, Unset):
            reviewee_role = self.reviewee_role.value

        reviewer_avatar_url = self.reviewer_avatar_url

        reviewer_id = self.reviewer_id

        reviewer_nickname = self.reviewer_nickname

        reviewer_verified = self.reviewer_verified

        task_id = self.task_id

        task_title = self.task_title

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if comment is not UNSET:
            field_dict["comment"] = comment
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if id is not UNSET:
            field_dict["id"] = id
        if rating is not UNSET:
            field_dict["rating"] = rating
        if reviewee_role is not UNSET:
            field_dict["revieweeRole"] = reviewee_role
        if reviewer_avatar_url is not UNSET:
            field_dict["reviewerAvatarUrl"] = reviewer_avatar_url
        if reviewer_id is not UNSET:
            field_dict["reviewerId"] = reviewer_id
        if reviewer_nickname is not UNSET:
            field_dict["reviewerNickname"] = reviewer_nickname
        if reviewer_verified is not UNSET:
            field_dict["reviewerVerified"] = reviewer_verified
        if task_id is not UNSET:
            field_dict["taskId"] = task_id
        if task_title is not UNSET:
            field_dict["taskTitle"] = task_title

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

        id = d.pop("id", UNSET)

        rating = d.pop("rating", UNSET)

        _reviewee_role = d.pop("revieweeRole", UNSET)
        reviewee_role: PublicReviewViewRevieweeRole | Unset
        if isinstance(_reviewee_role, Unset):
            reviewee_role = UNSET
        else:
            reviewee_role = PublicReviewViewRevieweeRole(_reviewee_role)

        reviewer_avatar_url = d.pop("reviewerAvatarUrl", UNSET)

        reviewer_id = d.pop("reviewerId", UNSET)

        reviewer_nickname = d.pop("reviewerNickname", UNSET)

        reviewer_verified = d.pop("reviewerVerified", UNSET)

        task_id = d.pop("taskId", UNSET)

        task_title = d.pop("taskTitle", UNSET)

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
