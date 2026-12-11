from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.message_view_context_type import MessageViewContextType
from ..models.message_view_type import MessageViewType
from ..types import UNSET, Unset

T = TypeVar("T", bound="MessageView")


@_attrs_define
class MessageView:
    """已保存的私聊消息

    Attributes:
        content (str | Unset):
        context_id (int | Unset):
        context_type (MessageViewContextType | Unset):
        conversation_id (int | Unset):
        created_at (datetime.datetime | Unset):
        file_id (int | Unset):
        id (int | Unset):
        image_url (str | Unset):
        sender_id (int | Unset):
        type_ (MessageViewType | Unset):
    """

    content: str | Unset = UNSET
    context_id: int | Unset = UNSET
    context_type: MessageViewContextType | Unset = UNSET
    conversation_id: int | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    file_id: int | Unset = UNSET
    id: int | Unset = UNSET
    image_url: str | Unset = UNSET
    sender_id: int | Unset = UNSET
    type_: MessageViewType | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        content = self.content

        context_id = self.context_id

        context_type: str | Unset = UNSET
        if not isinstance(self.context_type, Unset):
            context_type = self.context_type.value

        conversation_id = self.conversation_id

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        file_id = self.file_id

        id = self.id

        image_url = self.image_url

        sender_id = self.sender_id

        type_: str | Unset = UNSET
        if not isinstance(self.type_, Unset):
            type_ = self.type_.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if content is not UNSET:
            field_dict["content"] = content
        if context_id is not UNSET:
            field_dict["contextId"] = context_id
        if context_type is not UNSET:
            field_dict["contextType"] = context_type
        if conversation_id is not UNSET:
            field_dict["conversationId"] = conversation_id
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if file_id is not UNSET:
            field_dict["fileId"] = file_id
        if id is not UNSET:
            field_dict["id"] = id
        if image_url is not UNSET:
            field_dict["imageUrl"] = image_url
        if sender_id is not UNSET:
            field_dict["senderId"] = sender_id
        if type_ is not UNSET:
            field_dict["type"] = type_

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        content = d.pop("content", UNSET)

        context_id = d.pop("contextId", UNSET)

        _context_type = d.pop("contextType", UNSET)
        context_type: MessageViewContextType | Unset
        if isinstance(_context_type, Unset):
            context_type = UNSET
        else:
            context_type = MessageViewContextType(_context_type)

        conversation_id = d.pop("conversationId", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        file_id = d.pop("fileId", UNSET)

        id = d.pop("id", UNSET)

        image_url = d.pop("imageUrl", UNSET)

        sender_id = d.pop("senderId", UNSET)

        _type_ = d.pop("type", UNSET)
        type_: MessageViewType | Unset
        if isinstance(_type_, Unset):
            type_ = UNSET
        else:
            type_ = MessageViewType(_type_)

        message_view = cls(
            content=content,
            context_id=context_id,
            context_type=context_type,
            conversation_id=conversation_id,
            created_at=created_at,
            file_id=file_id,
            id=id,
            image_url=image_url,
            sender_id=sender_id,
            type_=type_,
        )

        message_view.additional_properties = d
        return message_view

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
