from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.user_search_view_campus import UserSearchViewCampus
from ..types import UNSET, Unset

T = TypeVar("T", bound="UserSearchView")


@_attrs_define
class UserSearchView:
    """
    Attributes:
        avatar_url (str | Unset):
        bio (str | Unset):
        campus (UserSearchViewCampus | Unset):
        college (str | Unset):
        followed_by_current_user (bool | Unset):
        nickname (str | Unset):
        user_id (int | Unset):
        verified (bool | Unset):
    """

    avatar_url: str | Unset = UNSET
    bio: str | Unset = UNSET
    campus: UserSearchViewCampus | Unset = UNSET
    college: str | Unset = UNSET
    followed_by_current_user: bool | Unset = UNSET
    nickname: str | Unset = UNSET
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

        followed_by_current_user = self.followed_by_current_user

        nickname = self.nickname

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
        if followed_by_current_user is not UNSET:
            field_dict["followedByCurrentUser"] = followed_by_current_user
        if nickname is not UNSET:
            field_dict["nickname"] = nickname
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
        campus: UserSearchViewCampus | Unset
        if isinstance(_campus, Unset):
            campus = UNSET
        else:
            campus = UserSearchViewCampus(_campus)

        college = d.pop("college", UNSET)

        followed_by_current_user = d.pop("followedByCurrentUser", UNSET)

        nickname = d.pop("nickname", UNSET)

        user_id = d.pop("userId", UNSET)

        verified = d.pop("verified", UNSET)

        user_search_view = cls(
            avatar_url=avatar_url,
            bio=bio,
            campus=campus,
            college=college,
            followed_by_current_user=followed_by_current_user,
            nickname=nickname,
            user_id=user_id,
            verified=verified,
        )

        user_search_view.additional_properties = d
        return user_search_view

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
