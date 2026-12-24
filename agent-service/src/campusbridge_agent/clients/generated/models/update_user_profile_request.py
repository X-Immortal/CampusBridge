from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.update_user_profile_request_campus import UpdateUserProfileRequestCampus
from ..types import UNSET, Unset

T = TypeVar("T", bound="UpdateUserProfileRequest")


@_attrs_define
class UpdateUserProfileRequest:
    """
    Attributes:
        nickname (str): 昵称长度按 Unicode 码点计算
        bio (str | Unset):
        campus (UpdateUserProfileRequestCampus | Unset):
        college (str | Unset):
        interest_tags (list[str] | Unset):
        skill_tags (list[str] | Unset):
    """

    nickname: str
    bio: str | Unset = UNSET
    campus: UpdateUserProfileRequestCampus | Unset = UNSET
    college: str | Unset = UNSET
    interest_tags: list[str] | Unset = UNSET
    skill_tags: list[str] | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        nickname = self.nickname

        bio = self.bio

        campus: str | Unset = UNSET
        if not isinstance(self.campus, Unset):
            campus = self.campus.value

        college = self.college

        interest_tags: list[str] | Unset = UNSET
        if not isinstance(self.interest_tags, Unset):
            interest_tags = self.interest_tags

        skill_tags: list[str] | Unset = UNSET
        if not isinstance(self.skill_tags, Unset):
            skill_tags = self.skill_tags

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "nickname": nickname,
            }
        )
        if bio is not UNSET:
            field_dict["bio"] = bio
        if campus is not UNSET:
            field_dict["campus"] = campus
        if college is not UNSET:
            field_dict["college"] = college
        if interest_tags is not UNSET:
            field_dict["interestTags"] = interest_tags
        if skill_tags is not UNSET:
            field_dict["skillTags"] = skill_tags

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        nickname = d.pop("nickname")

        bio = d.pop("bio", UNSET)

        _campus = d.pop("campus", UNSET)
        campus: UpdateUserProfileRequestCampus | Unset
        if isinstance(_campus, Unset):
            campus = UNSET
        else:
            campus = UpdateUserProfileRequestCampus(_campus)

        college = d.pop("college", UNSET)

        interest_tags = cast(list[str], d.pop("interestTags", UNSET))

        skill_tags = cast(list[str], d.pop("skillTags", UNSET))

        update_user_profile_request = cls(
            nickname=nickname,
            bio=bio,
            campus=campus,
            college=college,
            interest_tags=interest_tags,
            skill_tags=skill_tags,
        )

        update_user_profile_request.additional_properties = d
        return update_user_profile_request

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
