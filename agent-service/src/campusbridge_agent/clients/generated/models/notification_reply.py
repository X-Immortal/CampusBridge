from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="NotificationReply")


@_attrs_define
class NotificationReply:
    """
    Attributes:
        can_reply (bool):
        content (str):
        id (int):
        parent_content (None | str):
        parent_id (int | None):
        root_id (int):
        thumbnail_url (None | str):
    """

    can_reply: bool
    content: str
    id: int
    parent_content: None | str
    parent_id: int | None
    root_id: int
    thumbnail_url: None | str
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        can_reply = self.can_reply

        content = self.content

        id = self.id

        parent_content: None | str
        parent_content = self.parent_content

        parent_id: int | None
        parent_id = self.parent_id

        root_id = self.root_id

        thumbnail_url: None | str
        thumbnail_url = self.thumbnail_url

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "canReply": can_reply,
                "content": content,
                "id": id,
                "parentContent": parent_content,
                "parentId": parent_id,
                "rootId": root_id,
                "thumbnailUrl": thumbnail_url,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        can_reply = d.pop("canReply")

        content = d.pop("content")

        id = d.pop("id")

        def _parse_parent_content(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        parent_content = _parse_parent_content(d.pop("parentContent"))

        def _parse_parent_id(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        parent_id = _parse_parent_id(d.pop("parentId"))

        root_id = d.pop("rootId")

        def _parse_thumbnail_url(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        thumbnail_url = _parse_thumbnail_url(d.pop("thumbnailUrl"))

        notification_reply = cls(
            can_reply=can_reply,
            content=content,
            id=id,
            parent_content=parent_content,
            parent_id=parent_id,
            root_id=root_id,
            thumbnail_url=thumbnail_url,
        )

        notification_reply.additional_properties = d
        return notification_reply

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
