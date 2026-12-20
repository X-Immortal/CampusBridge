from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.user_profile_view_campus import UserProfileViewCampus
from ..types import UNSET, Unset

T = TypeVar("T", bound="UserProfileView")


@_attrs_define
class UserProfileView:
    """
    Attributes:
        avatar_url (str | Unset):
        bio (str | Unset):
        campus (UserProfileViewCampus | Unset):
        college (str | Unset):
        interest_tags (list[str] | Unset):
        masked_student_number (str | Unset):
        nickname (str | Unset):
        skill_tags (list[str] | Unset):
        user_id (int | Unset):
        verified (bool | Unset):
    """

    avatar_url: str | Unset = UNSET
    bio: str | Unset = UNSET
    campus: UserProfileViewCampus | Unset = UNSET
    college: str | Unset = UNSET
    interest_tags: list[str] | Unset = UNSET
    masked_student_number: str | Unset = UNSET
    nickname: str | Unset = UNSET
    skill_tags: list[str] | Unset = UNSET
    user_id: int | Unset = UNSET
    verified: bool | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        avatar_url = self.avatar_url

        bio = self.bio

        campus: str | Unset = UNSET
        if not isinstance(self.campus, Unset):
            campus = self.campus.value

        college = self.college

        interest_tags: list[str] | Unset = UNSET
        if not isinstance(self.interest_tags, Unset):
            interest_tags = self.interest_tags

        masked_student_number = self.masked_student_number

        nickname = self.nickname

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
        if interest_tags is not UNSET:
            field_dict["interestTags"] = interest_tags
        if masked_student_number is not UNSET:
            field_dict["maskedStudentNumber"] = masked_student_number
        if nickname is not UNSET:
            field_dict["nickname"] = nickname
        if skill_tags is not UNSET:
            field_dict["skillTags"] = skill_tags
        if user_id is not UNSET:
            field_dict["userId"] = user_id
        if verified is not UNSET:
            field_dict["verified"] = verified

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        avatar_url = d.pop("avatarUrl", UNSET)

        bio = d.pop("bio", UNSET)

        _campus = d.pop("campus", UNSET)
        campus: UserProfileViewCampus | Unset
        if isinstance(_campus, Unset):
            campus = UNSET
        else:
            campus = UserProfileViewCampus(_campus)

        college = d.pop("college", UNSET)

        interest_tags = cast(list[str], d.pop("interestTags", UNSET))

        masked_student_number = d.pop("maskedStudentNumber", UNSET)

        nickname = d.pop("nickname", UNSET)

        skill_tags = cast(list[str], d.pop("skillTags", UNSET))

        user_id = d.pop("userId", UNSET)

        verified = d.pop("verified", UNSET)

        user_profile_view = cls(
            avatar_url=avatar_url,
            bio=bio,
            campus=campus,
            college=college,
            interest_tags=interest_tags,
            masked_student_number=masked_student_number,
            nickname=nickname,
            skill_tags=skill_tags,
            user_id=user_id,
            verified=verified,
        )

        user_profile_view.additional_properties = d
        return user_profile_view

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
