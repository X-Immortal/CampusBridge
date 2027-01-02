from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.message_post import MessagePost
    from ..models.message_reply import MessageReply
    from ..models.message_task import MessageTask
    from ..models.message_text import MessageText
    from ..models.message_upload import MessageUpload
    from ..models.message_user import MessageUser


T = TypeVar("T", bound="CreateConversationRequest")


@_attrs_define
class CreateConversationRequest:
    """新建或打开私聊的请求

    Attributes:
        peer_user_id (UUID):
        initial_message (list[MessagePost | MessageReply | MessageTask | MessageText | MessageUpload | MessageUser] |
            None | Unset):
    """

    peer_user_id: UUID
    initial_message: (
        list[
            MessagePost
            | MessageReply
            | MessageTask
            | MessageText
            | MessageUpload
            | MessageUser
        ]
        | None
        | Unset
    ) = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        from ..models.message_post import MessagePost
        from ..models.message_reply import MessageReply
        from ..models.message_task import MessageTask
        from ..models.message_text import MessageText
        from ..models.message_user import MessageUser

        peer_user_id = str(self.peer_user_id)

        initial_message: list[dict[str, Any]] | None | Unset
        if isinstance(self.initial_message, Unset):
            initial_message = UNSET
        elif isinstance(self.initial_message, list):
            initial_message = []
            for initial_message_type_0_item_data in self.initial_message:
                initial_message_type_0_item: dict[str, Any]
                if (
                    isinstance(initial_message_type_0_item_data, MessageText)
                    or isinstance(initial_message_type_0_item_data, MessageTask)
                    or isinstance(initial_message_type_0_item_data, MessagePost)
                    or isinstance(initial_message_type_0_item_data, MessageUser)
                    or isinstance(initial_message_type_0_item_data, MessageReply)
                ):
                    initial_message_type_0_item = (
                        initial_message_type_0_item_data.to_dict()
                    )
                else:
                    initial_message_type_0_item = (
                        initial_message_type_0_item_data.to_dict()
                    )

                initial_message.append(initial_message_type_0_item)

        else:
            initial_message = self.initial_message

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "peerUserId": peer_user_id,
            }
        )
        if initial_message is not UNSET:
            field_dict["initialMessage"] = initial_message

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
        peer_user_id = UUID(d.pop("peerUserId"))

        def _parse_initial_message(
            data: object,
        ) -> (
            list[
                MessagePost
                | MessageReply
                | MessageTask
                | MessageText
                | MessageUpload
                | MessageUser
            ]
            | None
            | Unset
        ):
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, list):
                    raise TypeError()
                initial_message_type_0 = []
                _initial_message_type_0 = data
                for initial_message_type_0_item_data in _initial_message_type_0:

                    def _parse_initial_message_type_0_item(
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
                            componentsschemas_message_input_type_0 = (
                                MessageText.from_dict(data)
                            )

                            return componentsschemas_message_input_type_0
                        except (TypeError, ValueError, AttributeError, KeyError):
                            pass
                        try:
                            if not isinstance(data, dict):
                                raise TypeError()
                            componentsschemas_message_input_type_1 = (
                                MessageTask.from_dict(data)
                            )

                            return componentsschemas_message_input_type_1
                        except (TypeError, ValueError, AttributeError, KeyError):
                            pass
                        try:
                            if not isinstance(data, dict):
                                raise TypeError()
                            componentsschemas_message_input_type_2 = (
                                MessagePost.from_dict(data)
                            )

                            return componentsschemas_message_input_type_2
                        except (TypeError, ValueError, AttributeError, KeyError):
                            pass
                        try:
                            if not isinstance(data, dict):
                                raise TypeError()
                            componentsschemas_message_input_type_3 = (
                                MessageUser.from_dict(data)
                            )

                            return componentsschemas_message_input_type_3
                        except (TypeError, ValueError, AttributeError, KeyError):
                            pass
                        try:
                            if not isinstance(data, dict):
                                raise TypeError()
                            componentsschemas_message_input_type_4 = (
                                MessageReply.from_dict(data)
                            )

                            return componentsschemas_message_input_type_4
                        except (TypeError, ValueError, AttributeError, KeyError):
                            pass
                        if not isinstance(data, dict):
                            raise TypeError()
                        componentsschemas_message_input_type_5 = (
                            MessageUpload.from_dict(data)
                        )

                        return componentsschemas_message_input_type_5

                    initial_message_type_0_item = _parse_initial_message_type_0_item(
                        initial_message_type_0_item_data
                    )

                    initial_message_type_0.append(initial_message_type_0_item)

                return initial_message_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(
                list[
                    MessagePost
                    | MessageReply
                    | MessageTask
                    | MessageText
                    | MessageUpload
                    | MessageUser
                ]
                | None
                | Unset,
                data,
            )

        initial_message = _parse_initial_message(d.pop("initialMessage", UNSET))

        create_conversation_request = cls(
            peer_user_id=peer_user_id,
            initial_message=initial_message,
        )

        create_conversation_request.additional_properties = d
        return create_conversation_request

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
