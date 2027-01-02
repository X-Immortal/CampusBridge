from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.campus import Campus

if TYPE_CHECKING:
    from ..models.review_summary import ReviewSummary


T = TypeVar("T", bound="UserHomepageView")


@_attrs_define
class UserHomepageView:
    """
    Attributes:
        avatar_url (None | str):
        bio (None | str):
        campus (Campus | None):
        college (None | str):
        followed_by_current_user (bool):
        follower_count (int):
        following_count (int):
        interest_tags (list[str]):
        mutual_follow (bool):
        nickname (str):
        review_summary (ReviewSummary):
        skill_tags (list[str]):
        user_id (UUID):
        verified (bool):
    """

    avatar_url: None | str
    bio: None | str
    campus: Campus | None
    college: None | str
    followed_by_current_user: bool
    follower_count: int
    following_count: int
    interest_tags: list[str]
    mutual_follow: bool
    nickname: str
    review_summary: ReviewSummary
    skill_tags: list[str]
    user_id: UUID
    verified: bool
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        avatar_url: None | str
        avatar_url = self.avatar_url

        bio: None | str
        bio = self.bio

        campus: None | str
        if isinstance(self.campus, Campus):
            campus = self.campus.value
        else:
            campus = self.campus

        college: None | str
        college = self.college

        followed_by_current_user = self.followed_by_current_user

        follower_count = self.follower_count

        following_count = self.following_count

        interest_tags = self.interest_tags

        mutual_follow = self.mutual_follow

        nickname = self.nickname

        review_summary = self.review_summary.to_dict()

        skill_tags = self.skill_tags

        user_id = str(self.user_id)

        verified = self.verified

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "avatarUrl": avatar_url,
                "bio": bio,
                "campus": campus,
                "college": college,
                "followedByCurrentUser": followed_by_current_user,
                "followerCount": follower_count,
                "followingCount": following_count,
                "interestTags": interest_tags,
                "mutualFollow": mutual_follow,
                "nickname": nickname,
                "reviewSummary": review_summary,
                "skillTags": skill_tags,
                "userId": user_id,
                "verified": verified,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.review_summary import ReviewSummary

        d = dict(src_dict)

        def _parse_avatar_url(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        avatar_url = _parse_avatar_url(d.pop("avatarUrl"))

        def _parse_bio(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        bio = _parse_bio(d.pop("bio"))

        def _parse_campus(data: object) -> Campus | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                campus_type_0 = Campus(data)

                return campus_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(Campus | None, data)

        campus = _parse_campus(d.pop("campus"))

        def _parse_college(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        college = _parse_college(d.pop("college"))

        followed_by_current_user = d.pop("followedByCurrentUser")

        follower_count = d.pop("followerCount")

        following_count = d.pop("followingCount")

        interest_tags = cast(list[str], d.pop("interestTags"))

        mutual_follow = d.pop("mutualFollow")

        nickname = d.pop("nickname")

        review_summary = ReviewSummary.from_dict(d.pop("reviewSummary"))

        skill_tags = cast(list[str], d.pop("skillTags"))

        user_id = UUID(d.pop("userId"))

        verified = d.pop("verified")

        user_homepage_view = cls(
            avatar_url=avatar_url,
            bio=bio,
            campus=campus,
            college=college,
            followed_by_current_user=followed_by_current_user,
            follower_count=follower_count,
            following_count=following_count,
            interest_tags=interest_tags,
            mutual_follow=mutual_follow,
            nickname=nickname,
            review_summary=review_summary,
            skill_tags=skill_tags,
            user_id=user_id,
            verified=verified,
        )

        user_homepage_view.additional_properties = d
        return user_homepage_view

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
