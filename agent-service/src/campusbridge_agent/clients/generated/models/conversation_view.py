from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="ConversationView")


@_attrs_define
class ConversationView:
    """
    Attributes:
        created_at (datetime.datetime | Unset):
        id (int | Unset):
        last_message_at (datetime.datetime | Unset):
        last_message_id (int | Unset):
        last_message_preview (str | Unset):
        last_read_at (datetime.datetime | Unset):
        last_read_message_id (int | Unset):
        peer_avatar_url (str | Unset):
        peer_nickname (str | Unset):
        peer_user_id (int | Unset):
        unread_count (int | Unset):
    """

    created_at: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    last_message_at: datetime.datetime | Unset = UNSET
    last_message_id: int | Unset = UNSET
    last_message_preview: str | Unset = UNSET
    last_read_at: datetime.datetime | Unset = UNSET
    last_read_message_id: int | Unset = UNSET
    peer_avatar_url: str | Unset = UNSET
    peer_nickname: str | Unset = UNSET
    peer_user_id: int | Unset = UNSET
    unread_count: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        id = self.id

        last_message_at: str | Unset = UNSET
        if not isinstance(self.last_message_at, Unset):
            last_message_at = self.last_message_at.isoformat()

        last_message_id = self.last_message_id

        last_message_preview = self.last_message_preview

        last_read_at: str | Unset = UNSET
        if not isinstance(self.last_read_at, Unset):
            last_read_at = self.last_read_at.isoformat()

        last_read_message_id = self.last_read_message_id

        peer_avatar_url = self.peer_avatar_url

        peer_nickname = self.peer_nickname

        peer_user_id = self.peer_user_id

        unread_count = self.unread_count

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if id is not UNSET:
            field_dict["id"] = id
        if last_message_at is not UNSET:
            field_dict["lastMessageAt"] = last_message_at
        if last_message_id is not UNSET:
            field_dict["lastMessageId"] = last_message_id
        if last_message_preview is not UNSET:
            field_dict["lastMessagePreview"] = last_message_preview
        if last_read_at is not UNSET:
            field_dict["lastReadAt"] = last_read_at
        if last_read_message_id is not UNSET:
            field_dict["lastReadMessageId"] = last_read_message_id
        if peer_avatar_url is not UNSET:
            field_dict["peerAvatarUrl"] = peer_avatar_url
        if peer_nickname is not UNSET:
            field_dict["peerNickname"] = peer_nickname
        if peer_user_id is not UNSET:
            field_dict["peerUserId"] = peer_user_id
        if unread_count is not UNSET:
            field_dict["unreadCount"] = unread_count

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        id = d.pop("id", UNSET)

        _last_message_at = d.pop("lastMessageAt", UNSET)
        last_message_at: datetime.datetime | Unset
        if isinstance(_last_message_at, Unset):
            last_message_at = UNSET
        else:
            last_message_at = datetime.datetime.fromisoformat(_last_message_at)

        last_message_id = d.pop("lastMessageId", UNSET)

        last_message_preview = d.pop("lastMessagePreview", UNSET)

        _last_read_at = d.pop("lastReadAt", UNSET)
        last_read_at: datetime.datetime | Unset
        if isinstance(_last_read_at, Unset):
            last_read_at = UNSET
        else:
            last_read_at = datetime.datetime.fromisoformat(_last_read_at)

        last_read_message_id = d.pop("lastReadMessageId", UNSET)

        peer_avatar_url = d.pop("peerAvatarUrl", UNSET)

        peer_nickname = d.pop("peerNickname", UNSET)

        peer_user_id = d.pop("peerUserId", UNSET)

        unread_count = d.pop("unreadCount", UNSET)

        conversation_view = cls(
            created_at=created_at,
            id=id,
            last_message_at=last_message_at,
            last_message_id=last_message_id,
            last_message_preview=last_message_preview,
            last_read_at=last_read_at,
            last_read_message_id=last_read_message_id,
            peer_avatar_url=peer_avatar_url,
            peer_nickname=peer_nickname,
            peer_user_id=peer_user_id,
            unread_count=unread_count,
        )

        conversation_view.additional_properties = d
        return conversation_view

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
