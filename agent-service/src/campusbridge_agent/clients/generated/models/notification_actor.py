from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="NotificationActor")


@_attrs_define
class NotificationActor:
    """
    Attributes:
        avatar_url (str | Unset):
        can_follow (bool | Unset):
        following (bool | Unset):
        follows_you (bool | Unset):
        id (int | Unset):
        nickname (str | Unset):
    """

    avatar_url: str | Unset = UNSET
    can_follow: bool | Unset = UNSET
    following: bool | Unset = UNSET
    follows_you: bool | Unset = UNSET
    id: int | Unset = UNSET
    nickname: str | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        avatar_url = self.avatar_url

        can_follow = self.can_follow

        following = self.following

        follows_you = self.follows_you

        id = self.id

        nickname = self.nickname

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if avatar_url is not UNSET:
            field_dict["avatarUrl"] = avatar_url
        if can_follow is not UNSET:
            field_dict["canFollow"] = can_follow
        if following is not UNSET:
            field_dict["following"] = following
        if follows_you is not UNSET:
            field_dict["followsYou"] = follows_you
        if id is not UNSET:
            field_dict["id"] = id
        if nickname is not UNSET:
            field_dict["nickname"] = nickname

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        avatar_url = d.pop("avatarUrl", UNSET)

        can_follow = d.pop("canFollow", UNSET)

        following = d.pop("following", UNSET)

        follows_you = d.pop("followsYou", UNSET)

        id = d.pop("id", UNSET)

        nickname = d.pop("nickname", UNSET)

        notification_actor = cls(
            avatar_url=avatar_url,
            can_follow=can_follow,
            following=following,
            follows_you=follows_you,
            id=id,
            nickname=nickname,
        )

        notification_actor.additional_properties = d
        return notification_actor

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
