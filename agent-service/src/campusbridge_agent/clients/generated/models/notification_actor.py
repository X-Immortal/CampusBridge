from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="NotificationActor")


@_attrs_define
class NotificationActor:
    """
    Attributes:
        avatar_url (None | str):
        can_follow (bool):
        following (bool):
        follows_you (bool):
        id (UUID):
        nickname (str):
    """

    avatar_url: None | str
    can_follow: bool
    following: bool
    follows_you: bool
    id: UUID
    nickname: str
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        avatar_url: None | str
        avatar_url = self.avatar_url

        can_follow = self.can_follow

        following = self.following

        follows_you = self.follows_you

        id = str(self.id)

        nickname = self.nickname

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "avatarUrl": avatar_url,
                "canFollow": can_follow,
                "following": following,
                "followsYou": follows_you,
                "id": id,
                "nickname": nickname,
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

        can_follow = d.pop("canFollow")

        following = d.pop("following")

        follows_you = d.pop("followsYou")

        id = UUID(d.pop("id"))

        nickname = d.pop("nickname")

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
