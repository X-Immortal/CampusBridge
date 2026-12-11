from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="UserFollowView")


@_attrs_define
class UserFollowView:
    """
    Attributes:
        avatar_url (str | Unset):
        followed_at (datetime.datetime | Unset):
        mutual_follow (bool | Unset):
        nickname (str | Unset):
        user_id (int | Unset):
        verified (bool | Unset):
    """

    avatar_url: str | Unset = UNSET
    followed_at: datetime.datetime | Unset = UNSET
    mutual_follow: bool | Unset = UNSET
    nickname: str | Unset = UNSET
    user_id: int | Unset = UNSET
    verified: bool | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        avatar_url = self.avatar_url

        followed_at: str | Unset = UNSET
        if not isinstance(self.followed_at, Unset):
            followed_at = self.followed_at.isoformat()

        mutual_follow = self.mutual_follow

        nickname = self.nickname

        user_id = self.user_id

        verified = self.verified

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if avatar_url is not UNSET:
            field_dict["avatarUrl"] = avatar_url
        if followed_at is not UNSET:
            field_dict["followedAt"] = followed_at
        if mutual_follow is not UNSET:
            field_dict["mutualFollow"] = mutual_follow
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

        _followed_at = d.pop("followedAt", UNSET)
        followed_at: datetime.datetime | Unset
        if isinstance(_followed_at, Unset):
            followed_at = UNSET
        else:
            followed_at = datetime.datetime.fromisoformat(_followed_at)

        mutual_follow = d.pop("mutualFollow", UNSET)

        nickname = d.pop("nickname", UNSET)

        user_id = d.pop("userId", UNSET)

        verified = d.pop("verified", UNSET)

        user_follow_view = cls(
            avatar_url=avatar_url,
            followed_at=followed_at,
            mutual_follow=mutual_follow,
            nickname=nickname,
            user_id=user_id,
            verified=verified,
        )

        user_follow_view.additional_properties = d
        return user_follow_view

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
