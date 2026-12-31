from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="ConversationView")


@_attrs_define
class ConversationView:
    """
    Attributes:
        created_at (datetime.datetime):
        id (int):
        last_message_at (datetime.datetime | None):
        last_message_id (int | None):
        last_message_preview (None | str):
        last_read_at (datetime.datetime | None):
        last_read_message_id (int):
        peer_avatar_url (None | str):
        peer_nickname (None | str):
        peer_user_id (int):
        unread_count (int):
    """

    created_at: datetime.datetime
    id: int
    last_message_at: datetime.datetime | None
    last_message_id: int | None
    last_message_preview: None | str
    last_read_at: datetime.datetime | None
    last_read_message_id: int
    peer_avatar_url: None | str
    peer_nickname: None | str
    peer_user_id: int
    unread_count: int
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at = self.created_at.isoformat()

        id = self.id

        last_message_at: None | str
        if isinstance(self.last_message_at, datetime.datetime):
            last_message_at = self.last_message_at.isoformat()
        else:
            last_message_at = self.last_message_at

        last_message_id: int | None
        last_message_id = self.last_message_id

        last_message_preview: None | str
        last_message_preview = self.last_message_preview

        last_read_at: None | str
        if isinstance(self.last_read_at, datetime.datetime):
            last_read_at = self.last_read_at.isoformat()
        else:
            last_read_at = self.last_read_at

        last_read_message_id = self.last_read_message_id

        peer_avatar_url: None | str
        peer_avatar_url = self.peer_avatar_url

        peer_nickname: None | str
        peer_nickname = self.peer_nickname

        peer_user_id = self.peer_user_id

        unread_count = self.unread_count

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "createdAt": created_at,
                "id": id,
                "lastMessageAt": last_message_at,
                "lastMessageId": last_message_id,
                "lastMessagePreview": last_message_preview,
                "lastReadAt": last_read_at,
                "lastReadMessageId": last_read_message_id,
                "peerAvatarUrl": peer_avatar_url,
                "peerNickname": peer_nickname,
                "peerUserId": peer_user_id,
                "unreadCount": unread_count,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        id = d.pop("id")

        def _parse_last_message_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                last_message_at_type_0 = datetime.datetime.fromisoformat(data)

                return last_message_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        last_message_at = _parse_last_message_at(d.pop("lastMessageAt"))

        def _parse_last_message_id(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        last_message_id = _parse_last_message_id(d.pop("lastMessageId"))

        def _parse_last_message_preview(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        last_message_preview = _parse_last_message_preview(d.pop("lastMessagePreview"))

        def _parse_last_read_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                last_read_at_type_0 = datetime.datetime.fromisoformat(data)

                return last_read_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        last_read_at = _parse_last_read_at(d.pop("lastReadAt"))

        last_read_message_id = d.pop("lastReadMessageId")

        def _parse_peer_avatar_url(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        peer_avatar_url = _parse_peer_avatar_url(d.pop("peerAvatarUrl"))

        def _parse_peer_nickname(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        peer_nickname = _parse_peer_nickname(d.pop("peerNickname"))

        peer_user_id = d.pop("peerUserId")

        unread_count = d.pop("unreadCount")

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
