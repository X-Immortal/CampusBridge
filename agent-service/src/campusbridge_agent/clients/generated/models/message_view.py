from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.message_context_type import MessageContextType
from ..models.message_view_type import MessageViewType

T = TypeVar("T", bound="MessageView")


@_attrs_define
class MessageView:
    """已保存的私聊消息

    Attributes:
        content (str):
        context_id (int | None):
        context_type (MessageContextType | None):
        conversation_id (int):
        created_at (datetime.datetime):
        file_id (int | None):
        id (int):
        image_url (None | str):
        sender_id (int):
        type_ (MessageViewType):
    """

    content: str
    context_id: int | None
    context_type: MessageContextType | None
    conversation_id: int
    created_at: datetime.datetime
    file_id: int | None
    id: int
    image_url: None | str
    sender_id: int
    type_: MessageViewType
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        content = self.content

        context_id: int | None
        context_id = self.context_id

        context_type: None | str
        if isinstance(self.context_type, MessageContextType):
            context_type = self.context_type.value
        else:
            context_type = self.context_type

        conversation_id = self.conversation_id

        created_at = self.created_at.isoformat()

        file_id: int | None
        file_id = self.file_id

        id = self.id

        image_url: None | str
        image_url = self.image_url

        sender_id = self.sender_id

        type_ = self.type_.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "content": content,
                "contextId": context_id,
                "contextType": context_type,
                "conversationId": conversation_id,
                "createdAt": created_at,
                "fileId": file_id,
                "id": id,
                "imageUrl": image_url,
                "senderId": sender_id,
                "type": type_,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        content = d.pop("content")

        def _parse_context_id(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        context_id = _parse_context_id(d.pop("contextId"))

        def _parse_context_type(data: object) -> MessageContextType | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                context_type_type_0 = MessageContextType(data)

                return context_type_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(MessageContextType | None, data)

        context_type = _parse_context_type(d.pop("contextType"))

        conversation_id = d.pop("conversationId")

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        def _parse_file_id(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        file_id = _parse_file_id(d.pop("fileId"))

        id = d.pop("id")

        def _parse_image_url(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        image_url = _parse_image_url(d.pop("imageUrl"))

        sender_id = d.pop("senderId")

        type_ = MessageViewType(d.pop("type"))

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
