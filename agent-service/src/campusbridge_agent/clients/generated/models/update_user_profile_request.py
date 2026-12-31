from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.campus import Campus
from ..types import UNSET, Unset

T = TypeVar("T", bound="UpdateUserProfileRequest")


@_attrs_define
class UpdateUserProfileRequest:
    """
    Attributes:
        nickname (str): 昵称长度按 Unicode 码点计算
        bio (None | str | Unset):
        campus (Campus | None | Unset):
        college (None | str | Unset):
        interest_tags (list[str] | None | Unset):
        skill_tags (list[str] | None | Unset):
    """

    nickname: str
    bio: None | str | Unset = UNSET
    campus: Campus | None | Unset = UNSET
    college: None | str | Unset = UNSET
    interest_tags: list[str] | None | Unset = UNSET
    skill_tags: list[str] | None | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        nickname = self.nickname

        bio: None | str | Unset
        if isinstance(self.bio, Unset):
            bio = UNSET
        else:
            bio = self.bio

        campus: None | str | Unset
        if isinstance(self.campus, Unset):
            campus = UNSET
        elif isinstance(self.campus, Campus):
            campus = self.campus.value
        else:
            campus = self.campus

        college: None | str | Unset
        if isinstance(self.college, Unset):
            college = UNSET
        else:
            college = self.college

        interest_tags: list[str] | None | Unset
        if isinstance(self.interest_tags, Unset):
            interest_tags = UNSET
        elif isinstance(self.interest_tags, list):
            interest_tags = self.interest_tags

        else:
            interest_tags = self.interest_tags

        skill_tags: list[str] | None | Unset
        if isinstance(self.skill_tags, Unset):
            skill_tags = UNSET
        elif isinstance(self.skill_tags, list):
            skill_tags = self.skill_tags

        else:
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

        def _parse_bio(data: object) -> None | str | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(None | str | Unset, data)

        bio = _parse_bio(d.pop("bio", UNSET))

        def _parse_campus(data: object) -> Campus | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                campus_type_0 = Campus(data)

                return campus_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(Campus | None | Unset, data)

        campus = _parse_campus(d.pop("campus", UNSET))

        def _parse_college(data: object) -> None | str | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(None | str | Unset, data)

        college = _parse_college(d.pop("college", UNSET))

        def _parse_interest_tags(data: object) -> list[str] | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, list):
                    raise TypeError()
                interest_tags_type_0 = cast(list[str], data)

                return interest_tags_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(list[str] | None | Unset, data)

        interest_tags = _parse_interest_tags(d.pop("interestTags", UNSET))

        def _parse_skill_tags(data: object) -> list[str] | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, list):
                    raise TypeError()
                skill_tags_type_0 = cast(list[str], data)

                return skill_tags_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(list[str] | None | Unset, data)

        skill_tags = _parse_skill_tags(d.pop("skillTags", UNSET))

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
