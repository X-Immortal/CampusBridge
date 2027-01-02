from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="UserBlockView")


@_attrs_define
class UserBlockView:
    """
    Attributes:
        blocked_avatar_url (None | str):
        blocked_id (UUID):
        blocked_nickname (None | str):
        blocker_id (UUID):
        created_at (datetime.datetime):
        id (UUID):
    """

    blocked_avatar_url: None | str
    blocked_id: UUID
    blocked_nickname: None | str
    blocker_id: UUID
    created_at: datetime.datetime
    id: UUID
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        blocked_avatar_url: None | str
        blocked_avatar_url = self.blocked_avatar_url

        blocked_id = str(self.blocked_id)

        blocked_nickname: None | str
        blocked_nickname = self.blocked_nickname

        blocker_id = str(self.blocker_id)

        created_at = self.created_at.isoformat()

        id = str(self.id)

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "blockedAvatarUrl": blocked_avatar_url,
                "blockedId": blocked_id,
                "blockedNickname": blocked_nickname,
                "blockerId": blocker_id,
                "createdAt": created_at,
                "id": id,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)

        def _parse_blocked_avatar_url(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        blocked_avatar_url = _parse_blocked_avatar_url(d.pop("blockedAvatarUrl"))

        blocked_id = UUID(d.pop("blockedId"))

        def _parse_blocked_nickname(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        blocked_nickname = _parse_blocked_nickname(d.pop("blockedNickname"))

        blocker_id = UUID(d.pop("blockerId"))

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        id = UUID(d.pop("id"))

        user_block_view = cls(
            blocked_avatar_url=blocked_avatar_url,
            blocked_id=blocked_id,
            blocked_nickname=blocked_nickname,
            blocker_id=blocker_id,
            created_at=created_at,
            id=id,
        )

        user_block_view.additional_properties = d
        return user_block_view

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
