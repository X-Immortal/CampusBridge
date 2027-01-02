from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="UserFollowView")


@_attrs_define
class UserFollowView:
    """
    Attributes:
        avatar_url (None | str):
        followed_at (datetime.datetime):
        mutual_follow (bool):
        nickname (str):
        user_id (UUID):
        verified (bool):
    """

    avatar_url: None | str
    followed_at: datetime.datetime
    mutual_follow: bool
    nickname: str
    user_id: UUID
    verified: bool
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        avatar_url: None | str
        avatar_url = self.avatar_url

        followed_at = self.followed_at.isoformat()

        mutual_follow = self.mutual_follow

        nickname = self.nickname

        user_id = str(self.user_id)

        verified = self.verified

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "avatarUrl": avatar_url,
                "followedAt": followed_at,
                "mutualFollow": mutual_follow,
                "nickname": nickname,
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

        followed_at = datetime.datetime.fromisoformat(d.pop("followedAt"))

        mutual_follow = d.pop("mutualFollow")

        nickname = d.pop("nickname")

        user_id = UUID(d.pop("userId"))

        verified = d.pop("verified")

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
