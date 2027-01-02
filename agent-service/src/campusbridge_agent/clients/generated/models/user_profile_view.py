from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.campus import Campus

T = TypeVar("T", bound="UserProfileView")


@_attrs_define
class UserProfileView:
    """
    Attributes:
        avatar_url (None | str):
        bio (None | str):
        campus (Campus | None):
        college (None | str):
        interest_tags (list[str]):
        masked_student_number (None | str):
        nickname (str):
        skill_tags (list[str]):
        user_id (UUID):
        verified (bool):
    """

    avatar_url: None | str
    bio: None | str
    campus: Campus | None
    college: None | str
    interest_tags: list[str]
    masked_student_number: None | str
    nickname: str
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

        interest_tags = self.interest_tags

        masked_student_number: None | str
        masked_student_number = self.masked_student_number

        nickname = self.nickname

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
                "interestTags": interest_tags,
                "maskedStudentNumber": masked_student_number,
                "nickname": nickname,
                "skillTags": skill_tags,
                "userId": user_id,
                "verified": verified,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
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

        interest_tags = cast(list[str], d.pop("interestTags"))

        def _parse_masked_student_number(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        masked_student_number = _parse_masked_student_number(
            d.pop("maskedStudentNumber")
        )

        nickname = d.pop("nickname")

        skill_tags = cast(list[str], d.pop("skillTags"))

        user_id = UUID(d.pop("userId"))

        verified = d.pop("verified")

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
