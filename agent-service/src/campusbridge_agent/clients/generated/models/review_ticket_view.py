from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.review_ticket_view_status import ReviewTicketViewStatus
from ..models.review_ticket_view_target_type import ReviewTicketViewTargetType

if TYPE_CHECKING:
    from ..models.review_ticket_view_text_snapshot import ReviewTicketViewTextSnapshot


T = TypeVar("T", bound="ReviewTicketView")


@_attrs_define
class ReviewTicketView:
    """
    Attributes:
        author_id (int):
        created_at (datetime.datetime):
        decision_note (None | str):
        file_ids (list[int] | None):
        handled_at (datetime.datetime | None):
        handler_id (int | None):
        hit_reason (str):
        id (int):
        status (ReviewTicketViewStatus):
        target_id (int):
        target_type (ReviewTicketViewTargetType):
        text_snapshot (ReviewTicketViewTextSnapshot):
    """

    author_id: int
    created_at: datetime.datetime
    decision_note: None | str
    file_ids: list[int] | None
    handled_at: datetime.datetime | None
    handler_id: int | None
    hit_reason: str
    id: int
    status: ReviewTicketViewStatus
    target_id: int
    target_type: ReviewTicketViewTargetType
    text_snapshot: ReviewTicketViewTextSnapshot
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        author_id = self.author_id

        created_at = self.created_at.isoformat()

        decision_note: None | str
        decision_note = self.decision_note

        file_ids: list[int] | None
        if isinstance(self.file_ids, list):
            file_ids = self.file_ids

        else:
            file_ids = self.file_ids

        handled_at: None | str
        if isinstance(self.handled_at, datetime.datetime):
            handled_at = self.handled_at.isoformat()
        else:
            handled_at = self.handled_at

        handler_id: int | None
        handler_id = self.handler_id

        hit_reason = self.hit_reason

        id = self.id

        status = self.status.value

        target_id = self.target_id

        target_type = self.target_type.value

        text_snapshot = self.text_snapshot.to_dict()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "authorId": author_id,
                "createdAt": created_at,
                "decisionNote": decision_note,
                "fileIds": file_ids,
                "handledAt": handled_at,
                "handlerId": handler_id,
                "hitReason": hit_reason,
                "id": id,
                "status": status,
                "targetId": target_id,
                "targetType": target_type,
                "textSnapshot": text_snapshot,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.review_ticket_view_text_snapshot import (
            ReviewTicketViewTextSnapshot,
        )

        d = dict(src_dict)
        author_id = d.pop("authorId")

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        def _parse_decision_note(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        decision_note = _parse_decision_note(d.pop("decisionNote"))

        def _parse_file_ids(data: object) -> list[int] | None:
            if data is None:
                return data
            try:
                if not isinstance(data, list):
                    raise TypeError()
                file_ids_type_0 = cast(list[int], data)

                return file_ids_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(list[int] | None, data)

        file_ids = _parse_file_ids(d.pop("fileIds"))

        def _parse_handled_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                handled_at_type_0 = datetime.datetime.fromisoformat(data)

                return handled_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        handled_at = _parse_handled_at(d.pop("handledAt"))

        def _parse_handler_id(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        handler_id = _parse_handler_id(d.pop("handlerId"))

        hit_reason = d.pop("hitReason")

        id = d.pop("id")

        status = ReviewTicketViewStatus(d.pop("status"))

        target_id = d.pop("targetId")

        target_type = ReviewTicketViewTargetType(d.pop("targetType"))

        text_snapshot = ReviewTicketViewTextSnapshot.from_dict(d.pop("textSnapshot"))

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
