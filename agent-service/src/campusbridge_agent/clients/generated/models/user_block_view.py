from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="UserBlockView")


@_attrs_define
class UserBlockView:
    """
    Attributes:
        blocked_avatar_url (str | Unset):
        blocked_id (int | Unset):
        blocked_nickname (str | Unset):
        blocker_id (int | Unset):
        created_at (datetime.datetime | Unset):
        id (int | Unset):
    """

    blocked_avatar_url: str | Unset = UNSET
    blocked_id: int | Unset = UNSET
    blocked_nickname: str | Unset = UNSET
    blocker_id: int | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        blocked_avatar_url = self.blocked_avatar_url

        blocked_id = self.blocked_id

        blocked_nickname = self.blocked_nickname

        blocker_id = self.blocker_id

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        id = self.id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if blocked_avatar_url is not UNSET:
            field_dict["blockedAvatarUrl"] = blocked_avatar_url
        if blocked_id is not UNSET:
            field_dict["blockedId"] = blocked_id
        if blocked_nickname is not UNSET:
            field_dict["blockedNickname"] = blocked_nickname
        if blocker_id is not UNSET:
            field_dict["blockerId"] = blocker_id
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if id is not UNSET:
            field_dict["id"] = id

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        blocked_avatar_url = d.pop("blockedAvatarUrl", UNSET)

        blocked_id = d.pop("blockedId", UNSET)

        blocked_nickname = d.pop("blockedNickname", UNSET)

        blocker_id = d.pop("blockerId", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        id = d.pop("id", UNSET)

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
