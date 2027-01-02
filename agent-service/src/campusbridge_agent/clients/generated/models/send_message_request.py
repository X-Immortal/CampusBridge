from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

if TYPE_CHECKING:
    from ..models.message_post import MessagePost
    from ..models.message_reply import MessageReply
    from ..models.message_task import MessageTask
    from ..models.message_text import MessageText
    from ..models.message_upload import MessageUpload
    from ..models.message_user import MessageUser


T = TypeVar("T", bound="SendMessageRequest")


@_attrs_define
class SendMessageRequest:
    """文字与引用合计最多 2000 字，每个引用计一字。最多 9 张图片，按下标与上传文件一一对应

    Attributes:
        content (list[MessagePost | MessageReply | MessageTask | MessageText | MessageUpload | MessageUser]):
    """

    content: list[
        MessagePost
        | MessageReply
        | MessageTask
        | MessageText
        | MessageUpload
        | MessageUser
    ]
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        from ..models.message_post import MessagePost
        from ..models.message_reply import MessageReply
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
                or isinstance(content_item_data, MessageReply)
            ):
                content_item = content_item_data.to_dict()
            else:
                content_item = content_item_data.to_dict()

            content.append(content_item)

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "content": content,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.message_post import MessagePost
        from ..models.message_reply import MessageReply
        from ..models.message_task import MessageTask
        from ..models.message_text import MessageText
        from ..models.message_upload import MessageUpload
        from ..models.message_user import MessageUser

        d = dict(src_dict)
        content = []
        _content = d.pop("content")
        for content_item_data in _content:

            def _parse_content_item(
                data: object,
            ) -> (
                MessagePost
                | MessageReply
                | MessageTask
                | MessageText
                | MessageUpload
                | MessageUser
            ):
                try:
                    if not isinstance(data, dict):
                        raise TypeError()
                    componentsschemas_message_input_type_0 = MessageText.from_dict(data)

                    return componentsschemas_message_input_type_0
                except (TypeError, ValueError, AttributeError, KeyError):
                    pass
                try:
                    if not isinstance(data, dict):
                        raise TypeError()
                    componentsschemas_message_input_type_1 = MessageTask.from_dict(data)

                    return componentsschemas_message_input_type_1
                except (TypeError, ValueError, AttributeError, KeyError):
                    pass
                try:
                    if not isinstance(data, dict):
                        raise TypeError()
                    componentsschemas_message_input_type_2 = MessagePost.from_dict(data)

                    return componentsschemas_message_input_type_2
                except (TypeError, ValueError, AttributeError, KeyError):
                    pass
                try:
                    if not isinstance(data, dict):
                        raise TypeError()
                    componentsschemas_message_input_type_3 = MessageUser.from_dict(data)

                    return componentsschemas_message_input_type_3
                except (TypeError, ValueError, AttributeError, KeyError):
                    pass
                try:
                    if not isinstance(data, dict):
                        raise TypeError()
                    componentsschemas_message_input_type_4 = MessageReply.from_dict(
                        data
                    )

                    return componentsschemas_message_input_type_4
                except (TypeError, ValueError, AttributeError, KeyError):
                    pass
                if not isinstance(data, dict):
                    raise TypeError()
                componentsschemas_message_input_type_5 = MessageUpload.from_dict(data)

                return componentsschemas_message_input_type_5

            content_item = _parse_content_item(content_item_data)

            content.append(content_item)

        send_message_request = cls(
            content=content,
        )

        send_message_request.additional_properties = d
        return send_message_request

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
