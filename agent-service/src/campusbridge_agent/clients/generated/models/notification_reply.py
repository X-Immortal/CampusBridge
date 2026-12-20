from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="NotificationReply")


@_attrs_define
class NotificationReply:
    """
    Attributes:
        can_reply (bool | Unset):
        content (str | Unset):
        id (int | Unset):
        parent_content (str | Unset):
        parent_id (int | Unset):
        root_id (int | Unset):
        thumbnail_url (str | Unset):
    """

    can_reply: bool | Unset = UNSET
    content: str | Unset = UNSET
    id: int | Unset = UNSET
    parent_content: str | Unset = UNSET
    parent_id: int | Unset = UNSET
    root_id: int | Unset = UNSET
    thumbnail_url: str | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        can_reply = self.can_reply

        content = self.content

        id = self.id

        parent_content = self.parent_content

        parent_id = self.parent_id

        root_id = self.root_id

        thumbnail_url = self.thumbnail_url

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if can_reply is not UNSET:
            field_dict["canReply"] = can_reply
        if content is not UNSET:
            field_dict["content"] = content
        if id is not UNSET:
            field_dict["id"] = id
        if parent_content is not UNSET:
            field_dict["parentContent"] = parent_content
        if parent_id is not UNSET:
            field_dict["parentId"] = parent_id
        if root_id is not UNSET:
            field_dict["rootId"] = root_id
        if thumbnail_url is not UNSET:
            field_dict["thumbnailUrl"] = thumbnail_url

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        can_reply = d.pop("canReply", UNSET)

        content = d.pop("content", UNSET)

        id = d.pop("id", UNSET)

        parent_content = d.pop("parentContent", UNSET)

        parent_id = d.pop("parentId", UNSET)

        root_id = d.pop("rootId", UNSET)

        thumbnail_url = d.pop("thumbnailUrl", UNSET)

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
