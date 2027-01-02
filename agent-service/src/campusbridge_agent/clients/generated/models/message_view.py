from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.message_view_type import MessageViewType

if TYPE_CHECKING:
    from ..models.message_post import MessagePost
    from ..models.message_reply import MessageReply
    from ..models.message_task import MessageTask
    from ..models.message_text import MessageText
    from ..models.message_user import MessageUser


T = TypeVar("T", bound="MessageView")


@_attrs_define
class MessageView:
    """已保存的私聊消息

    Attributes:
        content (list[MessagePost | MessageReply | MessageTask | MessageText | MessageUser]):
        conversation_id (int):
        created_at (datetime.datetime):
        file_id (int | None):
        id (int):
        image_url (None | str):
        sender_id (int):
        type_ (MessageViewType):
    """

    content: list[MessagePost | MessageReply | MessageTask | MessageText | MessageUser]
    conversation_id: int
    created_at: datetime.datetime
    file_id: int | None
    id: int
    image_url: None | str
    sender_id: int
    type_: MessageViewType
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        from ..models.message_post import MessagePost
        from ..models.message_task import MessageTask
        from ..models.message_text import MessageText
        from ..models.message_user import MessageUser

        content = []
        for content_item_data in self.content:
            content_item: dict[str, Any]
            if (
                isinstance(content_item_data, MessageText)
                or isinstance(content_item_data, MessageTask)
                or isinstance(content_item_data, MessagePost)
                or isinstance(content_item_data, MessageUser)
            ):
                content_item = content_item_data.to_dict()
            else:
                content_item = content_item_data.to_dict()

            content.append(content_item)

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
        from ..models.message_post import MessagePost
        from ..models.message_reply import MessageReply
        from ..models.message_task import MessageTask
        from ..models.message_text import MessageText
        from ..models.message_user import MessageUser

        d = dict(src_dict)
        content = []
        _content = d.pop("content")
        for content_item_data in _content:

            def _parse_content_item(
                data: object,
            ) -> MessagePost | MessageReply | MessageTask | MessageText | MessageUser:
                try:
                    if not isinstance(data, dict):
                        raise TypeError()
                    componentsschemas_message_part_type_0 = MessageText.from_dict(data)

                    return componentsschemas_message_part_type_0
                except (TypeError, ValueError, AttributeError, KeyError):
                    pass
                try:
                    if not isinstance(data, dict):
                        raise TypeError()
                    componentsschemas_message_part_type_1 = MessageTask.from_dict(data)

                    return componentsschemas_message_part_type_1
                except (TypeError, ValueError, AttributeError, KeyError):
                    pass
                try:
                    if not isinstance(data, dict):
                        raise TypeError()
                    componentsschemas_message_part_type_2 = MessagePost.from_dict(data)

                    return componentsschemas_message_part_type_2
                except (TypeError, ValueError, AttributeError, KeyError):
                    pass
                try:
                    if not isinstance(data, dict):
                        raise TypeError()
                    componentsschemas_message_part_type_3 = MessageUser.from_dict(data)

                    return componentsschemas_message_part_type_3
                except (TypeError, ValueError, AttributeError, KeyError):
                    pass
                if not isinstance(data, dict):
                    raise TypeError()
                componentsschemas_message_part_type_4 = MessageReply.from_dict(data)

                return componentsschemas_message_part_type_4

            content_item = _parse_content_item(content_item_data)

            content.append(content_item)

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
