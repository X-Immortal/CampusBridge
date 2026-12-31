from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.notification_view_related_type import NotificationViewRelatedType
from ..models.notification_view_type import NotificationViewType

if TYPE_CHECKING:
    from ..models.notification_actor import NotificationActor
    from ..models.notification_reply import NotificationReply


T = TypeVar("T", bound="NotificationView")


@_attrs_define
class NotificationView:
    """站内通知

    Attributes:
        actor (None | NotificationActor):
        application_id (int | None):
        content (str):
        created_at (datetime.datetime):
        id (int):
        negotiation_id (int | None):
        proof_id (int | None):
        read_at (datetime.datetime | None):
        related_id (int | None):
        related_type (NotificationViewRelatedType):
        reply (None | NotificationReply):
        subject_title (None | str):
        target_unavailable (bool):
        title (str):
        type_ (NotificationViewType): 站内通知的业务类型
    """

    actor: None | NotificationActor
    application_id: int | None
    content: str
    created_at: datetime.datetime
    id: int
    negotiation_id: int | None
    proof_id: int | None
    read_at: datetime.datetime | None
    related_id: int | None
    related_type: NotificationViewRelatedType
    reply: None | NotificationReply
    subject_title: None | str
    target_unavailable: bool
    title: str
    type_: NotificationViewType
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        from ..models.notification_actor import NotificationActor
        from ..models.notification_reply import NotificationReply

        actor: dict[str, Any] | None
        if isinstance(self.actor, NotificationActor):
            actor = self.actor.to_dict()
        else:
            actor = self.actor

        application_id: int | None
        application_id = self.application_id

        content = self.content

        created_at = self.created_at.isoformat()

        id = self.id

        negotiation_id: int | None
        negotiation_id = self.negotiation_id

        proof_id: int | None
        proof_id = self.proof_id

        read_at: None | str
        if isinstance(self.read_at, datetime.datetime):
            read_at = self.read_at.isoformat()
        else:
            read_at = self.read_at

        related_id: int | None
        related_id = self.related_id

        related_type = self.related_type.value

        reply: dict[str, Any] | None
        if isinstance(self.reply, NotificationReply):
            reply = self.reply.to_dict()
        else:
            reply = self.reply

        subject_title: None | str
        subject_title = self.subject_title

        target_unavailable = self.target_unavailable

        title = self.title

        type_ = self.type_.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "actor": actor,
                "applicationId": application_id,
                "content": content,
                "createdAt": created_at,
                "id": id,
                "negotiationId": negotiation_id,
                "proofId": proof_id,
                "readAt": read_at,
                "relatedId": related_id,
                "relatedType": related_type,
                "reply": reply,
                "subjectTitle": subject_title,
                "targetUnavailable": target_unavailable,
                "title": title,
                "type": type_,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.notification_actor import NotificationActor
        from ..models.notification_reply import NotificationReply

        d = dict(src_dict)

        def _parse_actor(data: object) -> None | NotificationActor:
            if data is None:
                return data
            try:
                if not isinstance(data, dict):
                    raise TypeError()
                actor_type_0 = NotificationActor.from_dict(data)

                return actor_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | NotificationActor, data)

        actor = _parse_actor(d.pop("actor"))

        def _parse_application_id(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        application_id = _parse_application_id(d.pop("applicationId"))

        content = d.pop("content")

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        id = d.pop("id")

        def _parse_negotiation_id(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        negotiation_id = _parse_negotiation_id(d.pop("negotiationId"))

        def _parse_proof_id(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        proof_id = _parse_proof_id(d.pop("proofId"))

        def _parse_read_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                read_at_type_0 = datetime.datetime.fromisoformat(data)

                return read_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        read_at = _parse_read_at(d.pop("readAt"))

        def _parse_related_id(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        related_id = _parse_related_id(d.pop("relatedId"))

        related_type = NotificationViewRelatedType(d.pop("relatedType"))

        def _parse_reply(data: object) -> None | NotificationReply:
            if data is None:
                return data
            try:
                if not isinstance(data, dict):
                    raise TypeError()
                reply_type_0 = NotificationReply.from_dict(data)

                return reply_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | NotificationReply, data)

        reply = _parse_reply(d.pop("reply"))

        def _parse_subject_title(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        subject_title = _parse_subject_title(d.pop("subjectTitle"))

        target_unavailable = d.pop("targetUnavailable")

        title = d.pop("title")

        type_ = NotificationViewType(d.pop("type"))

        notification_view = cls(
            actor=actor,
            application_id=application_id,
            content=content,
            created_at=created_at,
            id=id,
            negotiation_id=negotiation_id,
            proof_id=proof_id,
            read_at=read_at,
            related_id=related_id,
            related_type=related_type,
            reply=reply,
            subject_title=subject_title,
            target_unavailable=target_unavailable,
            title=title,
            type_=type_,
        )

        notification_view.additional_properties = d
        return notification_view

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
