from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.user_homepage_view_credit_level import UserHomepageViewCreditLevel
from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.review_summary import ReviewSummary


T = TypeVar("T", bound="UserHomepageView")


@_attrs_define
class UserHomepageView:
    """
    Attributes:
        avatar_url (str | Unset):
        bio (str | Unset):
        campus (str | Unset):
        college (str | Unset):
        credit_level (UserHomepageViewCreditLevel | Unset): 由信用分确定的信用档位
        credit_score (int | Unset):
        followed_by_current_user (bool | Unset):
        follower_count (int | Unset):
        following_count (int | Unset):
        interest_tags (list[str] | Unset):
        mutual_follow (bool | Unset):
        nickname (str | Unset):
        review_summary (ReviewSummary | Unset):
        skill_tags (list[str] | Unset):
        user_id (int | Unset):
        verified (bool | Unset):
    """

    avatar_url: str | Unset = UNSET
    bio: str | Unset = UNSET
    campus: str | Unset = UNSET
    college: str | Unset = UNSET
    credit_level: UserHomepageViewCreditLevel | Unset = UNSET
    credit_score: int | Unset = UNSET
    followed_by_current_user: bool | Unset = UNSET
    follower_count: int | Unset = UNSET
    following_count: int | Unset = UNSET
    interest_tags: list[str] | Unset = UNSET
    mutual_follow: bool | Unset = UNSET
    nickname: str | Unset = UNSET
    review_summary: ReviewSummary | Unset = UNSET
    skill_tags: list[str] | Unset = UNSET
    user_id: int | Unset = UNSET
    verified: bool | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        avatar_url = self.avatar_url

        bio = self.bio

        campus = self.campus

        college = self.college

        credit_level: str | Unset = UNSET
        if not isinstance(self.credit_level, Unset):
            credit_level = self.credit_level.value

        credit_score = self.credit_score

        followed_by_current_user = self.followed_by_current_user

        follower_count = self.follower_count

        following_count = self.following_count

        interest_tags: list[str] | Unset = UNSET
        if not isinstance(self.interest_tags, Unset):
            interest_tags = self.interest_tags

        mutual_follow = self.mutual_follow

        nickname = self.nickname

        review_summary: dict[str, Any] | Unset = UNSET
        if not isinstance(self.review_summary, Unset):
            review_summary = self.review_summary.to_dict()

        skill_tags: list[str] | Unset = UNSET
        if not isinstance(self.skill_tags, Unset):
            skill_tags = self.skill_tags

        user_id = self.user_id

        verified = self.verified

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if avatar_url is not UNSET:
            field_dict["avatarUrl"] = avatar_url
        if bio is not UNSET:
            field_dict["bio"] = bio
        if campus is not UNSET:
            field_dict["campus"] = campus
        if college is not UNSET:
            field_dict["college"] = college
        if credit_level is not UNSET:
            field_dict["creditLevel"] = credit_level
        if credit_score is not UNSET:
            field_dict["creditScore"] = credit_score
        if followed_by_current_user is not UNSET:
            field_dict["followedByCurrentUser"] = followed_by_current_user
        if follower_count is not UNSET:
            field_dict["followerCount"] = follower_count
        if following_count is not UNSET:
            field_dict["followingCount"] = following_count
        if interest_tags is not UNSET:
            field_dict["interestTags"] = interest_tags
        if mutual_follow is not UNSET:
            field_dict["mutualFollow"] = mutual_follow
        if nickname is not UNSET:
            field_dict["nickname"] = nickname
        if review_summary is not UNSET:
            field_dict["reviewSummary"] = review_summary
        if skill_tags is not UNSET:
            field_dict["skillTags"] = skill_tags
        if user_id is not UNSET:
            field_dict["userId"] = user_id
        if verified is not UNSET:
            field_dict["verified"] = verified

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.review_summary import ReviewSummary

        d = dict(src_dict)
        avatar_url = d.pop("avatarUrl", UNSET)

        bio = d.pop("bio", UNSET)

        campus = d.pop("campus", UNSET)

        college = d.pop("college", UNSET)

        _credit_level = d.pop("creditLevel", UNSET)
        credit_level: UserHomepageViewCreditLevel | Unset
        if isinstance(_credit_level, Unset):
            credit_level = UNSET
        else:
            credit_level = UserHomepageViewCreditLevel(_credit_level)

        credit_score = d.pop("creditScore", UNSET)

        followed_by_current_user = d.pop("followedByCurrentUser", UNSET)

        follower_count = d.pop("followerCount", UNSET)

        following_count = d.pop("followingCount", UNSET)

        interest_tags = cast(list[str], d.pop("interestTags", UNSET))

        mutual_follow = d.pop("mutualFollow", UNSET)

        nickname = d.pop("nickname", UNSET)

        _review_summary = d.pop("reviewSummary", UNSET)
        review_summary: ReviewSummary | Unset
        if isinstance(_review_summary, Unset):
            review_summary = UNSET
        else:
            review_summary = ReviewSummary.from_dict(_review_summary)

        skill_tags = cast(list[str], d.pop("skillTags", UNSET))

        user_id = d.pop("userId", UNSET)

        verified = d.pop("verified", UNSET)

        user_homepage_view = cls(
            avatar_url=avatar_url,
            bio=bio,
            campus=campus,
            college=college,
            credit_level=credit_level,
            credit_score=credit_score,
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
