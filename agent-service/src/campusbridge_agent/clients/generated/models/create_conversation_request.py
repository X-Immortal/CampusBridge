from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.message_context import MessageContext


T = TypeVar("T", bound="CreateConversationRequest")


@_attrs_define
class CreateConversationRequest:
    """新建或打开私聊的请求

    Attributes:
        peer_user_id (UUID):
        context (MessageContext | None | Unset):
        initial_message (None | str | Unset):
    """

    peer_user_id: UUID
    context: MessageContext | None | Unset = UNSET
    initial_message: None | str | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        from ..models.message_context import MessageContext

        peer_user_id = str(self.peer_user_id)

        context: dict[str, Any] | None | Unset
        if isinstance(self.context, Unset):
            context = UNSET
        elif isinstance(self.context, MessageContext):
            context = self.context.to_dict()
        else:
            context = self.context

        initial_message: None | str | Unset
        if isinstance(self.initial_message, Unset):
            initial_message = UNSET
        else:
            initial_message = self.initial_message

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "peerUserId": peer_user_id,
            }
        )
        if context is not UNSET:
            field_dict["context"] = context
        if initial_message is not UNSET:
            field_dict["initialMessage"] = initial_message

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.message_context import MessageContext

        d = dict(src_dict)
        peer_user_id = UUID(d.pop("peerUserId"))

        def _parse_context(data: object) -> MessageContext | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, dict):
                    raise TypeError()
                context_type_0 = MessageContext.from_dict(data)

                return context_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(MessageContext | None | Unset, data)

        context = _parse_context(d.pop("context", UNSET))

        def _parse_initial_message(data: object) -> None | str | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(None | str | Unset, data)

        initial_message = _parse_initial_message(d.pop("initialMessage", UNSET))

        create_conversation_request = cls(
            peer_user_id=peer_user_id,
            context=context,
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
