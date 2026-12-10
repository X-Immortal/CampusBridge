from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.review_ticket_view_status import ReviewTicketViewStatus
from ..models.review_ticket_view_target_type import ReviewTicketViewTargetType
from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.review_ticket_view_text_snapshot import ReviewTicketViewTextSnapshot


T = TypeVar("T", bound="ReviewTicketView")


@_attrs_define
class ReviewTicketView:
    """
    Attributes:
        author_id (int | Unset):
        created_at (datetime.datetime | Unset):
        decision_note (str | Unset):
        file_ids (list[int] | Unset):
        handled_at (datetime.datetime | Unset):
        handler_id (int | Unset):
        hit_reason (str | Unset):
        id (int | Unset):
        status (ReviewTicketViewStatus | Unset):
        target_id (int | Unset):
        target_type (ReviewTicketViewTargetType | Unset):
        text_snapshot (ReviewTicketViewTextSnapshot | Unset):
    """

    author_id: int | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    decision_note: str | Unset = UNSET
    file_ids: list[int] | Unset = UNSET
    handled_at: datetime.datetime | Unset = UNSET
    handler_id: int | Unset = UNSET
    hit_reason: str | Unset = UNSET
    id: int | Unset = UNSET
    status: ReviewTicketViewStatus | Unset = UNSET
    target_id: int | Unset = UNSET
    target_type: ReviewTicketViewTargetType | Unset = UNSET
    text_snapshot: ReviewTicketViewTextSnapshot | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        author_id = self.author_id

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        decision_note = self.decision_note

        file_ids: list[int] | Unset = UNSET
        if not isinstance(self.file_ids, Unset):
            file_ids = self.file_ids

        handled_at: str | Unset = UNSET
        if not isinstance(self.handled_at, Unset):
            handled_at = self.handled_at.isoformat()

        handler_id = self.handler_id

        hit_reason = self.hit_reason

        id = self.id

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        target_id = self.target_id

        target_type: str | Unset = UNSET
        if not isinstance(self.target_type, Unset):
            target_type = self.target_type.value

        text_snapshot: dict[str, Any] | Unset = UNSET
        if not isinstance(self.text_snapshot, Unset):
            text_snapshot = self.text_snapshot.to_dict()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if author_id is not UNSET:
            field_dict["authorId"] = author_id
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if decision_note is not UNSET:
            field_dict["decisionNote"] = decision_note
        if file_ids is not UNSET:
            field_dict["fileIds"] = file_ids
        if handled_at is not UNSET:
            field_dict["handledAt"] = handled_at
        if handler_id is not UNSET:
            field_dict["handlerId"] = handler_id
        if hit_reason is not UNSET:
            field_dict["hitReason"] = hit_reason
        if id is not UNSET:
            field_dict["id"] = id
        if status is not UNSET:
            field_dict["status"] = status
        if target_id is not UNSET:
            field_dict["targetId"] = target_id
        if target_type is not UNSET:
            field_dict["targetType"] = target_type
        if text_snapshot is not UNSET:
            field_dict["textSnapshot"] = text_snapshot

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.review_ticket_view_text_snapshot import (
            ReviewTicketViewTextSnapshot,
        )

        d = dict(src_dict)
        author_id = d.pop("authorId", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        decision_note = d.pop("decisionNote", UNSET)

        file_ids = cast(list[int], d.pop("fileIds", UNSET))

        _handled_at = d.pop("handledAt", UNSET)
        handled_at: datetime.datetime | Unset
        if isinstance(_handled_at, Unset):
            handled_at = UNSET
        else:
            handled_at = datetime.datetime.fromisoformat(_handled_at)

        handler_id = d.pop("handlerId", UNSET)

        hit_reason = d.pop("hitReason", UNSET)

        id = d.pop("id", UNSET)

        _status = d.pop("status", UNSET)
        status: ReviewTicketViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = ReviewTicketViewStatus(_status)

        target_id = d.pop("targetId", UNSET)

        _target_type = d.pop("targetType", UNSET)
        target_type: ReviewTicketViewTargetType | Unset
        if isinstance(_target_type, Unset):
            target_type = UNSET
        else:
            target_type = ReviewTicketViewTargetType(_target_type)

        _text_snapshot = d.pop("textSnapshot", UNSET)
        text_snapshot: ReviewTicketViewTextSnapshot | Unset
        if isinstance(_text_snapshot, Unset):
            text_snapshot = UNSET
        else:
            text_snapshot = ReviewTicketViewTextSnapshot.from_dict(_text_snapshot)

        review_ticket_view = cls(
            author_id=author_id,
            created_at=created_at,
            decision_note=decision_note,
            file_ids=file_ids,
            handled_at=handled_at,
            handler_id=handler_id,
            hit_reason=hit_reason,
            id=id,
            status=status,
            target_id=target_id,
            target_type=target_type,
            text_snapshot=text_snapshot,
        )

        review_ticket_view.additional_properties = d
        return review_ticket_view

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
