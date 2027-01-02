from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.message_reply_type import MessageReplyType

T = TypeVar("T", bound="MessageReply")


@_attrs_define
class MessageReply:
    """
    Attributes:
        post_id (UUID):
        reply_id (UUID):
        type_ (MessageReplyType):
    """

    post_id: UUID
    reply_id: UUID
    type_: MessageReplyType
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        post_id = str(self.post_id)

        reply_id = str(self.reply_id)

        type_ = self.type_.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "postId": post_id,
                "replyId": reply_id,
                "type": type_,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        post_id = UUID(d.pop("postId"))

        reply_id = UUID(d.pop("replyId"))

        type_ = MessageReplyType(d.pop("type"))

        message_reply = cls(
            post_id=post_id,
            reply_id=reply_id,
            type_=type_,
        )

        message_reply.additional_properties = d
        return message_reply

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
