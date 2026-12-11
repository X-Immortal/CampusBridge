from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="UserSearchView")


@_attrs_define
class UserSearchView:
    """
    Attributes:
        avatar_url (str | Unset):
        campus (str | Unset):
        nickname (str | Unset):
        user_id (int | Unset):
        verified (bool | Unset):
    """

    avatar_url: str | Unset = UNSET
    campus: str | Unset = UNSET
    nickname: str | Unset = UNSET
    user_id: int | Unset = UNSET
    verified: bool | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        avatar_url = self.avatar_url

        campus = self.campus

        nickname = self.nickname

        user_id = self.user_id

        verified = self.verified

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if avatar_url is not UNSET:
            field_dict["avatarUrl"] = avatar_url
        if campus is not UNSET:
            field_dict["campus"] = campus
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

        campus = d.pop("campus", UNSET)

        nickname = d.pop("nickname", UNSET)

        user_id = d.pop("userId", UNSET)

        verified = d.pop("verified", UNSET)

        user_search_view = cls(
            avatar_url=avatar_url,
            campus=campus,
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
