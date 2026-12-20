from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.task_history_view_event_type import TaskHistoryViewEventType
from ..models.task_history_view_from_status import TaskHistoryViewFromStatus
from ..models.task_history_view_to_status import TaskHistoryViewToStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="TaskHistoryView")


@_attrs_define
class TaskHistoryView:
    """任务的状态流转记录

    Attributes:
        event_type (TaskHistoryViewEventType):
        to_status (TaskHistoryViewToStatus): 任务状态
        created_at (datetime.datetime | Unset):
        from_status (TaskHistoryViewFromStatus | Unset): 首次发布时为空
        id (int | Unset):
        negotiation_id (int | Unset):
        new_deadline (datetime.datetime | Unset):
        note (None | str | Unset):
        operator_id (int | Unset):
        original_deadline (datetime.datetime | Unset):
        task_id (int | Unset):
    """

    event_type: TaskHistoryViewEventType
    to_status: TaskHistoryViewToStatus
    created_at: datetime.datetime | Unset = UNSET
    from_status: TaskHistoryViewFromStatus | Unset = UNSET
    id: int | Unset = UNSET
    negotiation_id: int | Unset = UNSET
    new_deadline: datetime.datetime | Unset = UNSET
    note: None | str | Unset = UNSET
    operator_id: int | Unset = UNSET
    original_deadline: datetime.datetime | Unset = UNSET
    task_id: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        event_type = self.event_type.value

        to_status = self.to_status.value

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        from_status: str | Unset = UNSET
        if not isinstance(self.from_status, Unset):
            from_status = self.from_status.value

        id = self.id

        negotiation_id = self.negotiation_id

        new_deadline: str | Unset = UNSET
        if not isinstance(self.new_deadline, Unset):
            new_deadline = self.new_deadline.isoformat()

        note: None | str | Unset
        if isinstance(self.note, Unset):
            note = UNSET
        else:
            note = self.note

        operator_id = self.operator_id

        original_deadline: str | Unset = UNSET
        if not isinstance(self.original_deadline, Unset):
            original_deadline = self.original_deadline.isoformat()

        task_id = self.task_id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "eventType": event_type,
                "toStatus": to_status,
            }
        )
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if from_status is not UNSET:
            field_dict["fromStatus"] = from_status
        if id is not UNSET:
            field_dict["id"] = id
        if negotiation_id is not UNSET:
            field_dict["negotiationId"] = negotiation_id
        if new_deadline is not UNSET:
            field_dict["newDeadline"] = new_deadline
        if note is not UNSET:
            field_dict["note"] = note
        if operator_id is not UNSET:
            field_dict["operatorId"] = operator_id
        if original_deadline is not UNSET:
            field_dict["originalDeadline"] = original_deadline
        if task_id is not UNSET:
            field_dict["taskId"] = task_id

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        event_type = TaskHistoryViewEventType(d.pop("eventType"))

        to_status = TaskHistoryViewToStatus(d.pop("toStatus"))

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        _from_status = d.pop("fromStatus", UNSET)
        from_status: TaskHistoryViewFromStatus | Unset
        if isinstance(_from_status, Unset):
            from_status = UNSET
        else:
            from_status = TaskHistoryViewFromStatus(_from_status)

        id = d.pop("id", UNSET)

        negotiation_id = d.pop("negotiationId", UNSET)

        _new_deadline = d.pop("newDeadline", UNSET)
        new_deadline: datetime.datetime | Unset
        if isinstance(_new_deadline, Unset):
            new_deadline = UNSET
        else:
            new_deadline = datetime.datetime.fromisoformat(_new_deadline)

        def _parse_note(data: object) -> None | str | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(None | str | Unset, data)

        note = _parse_note(d.pop("note", UNSET))

        operator_id = d.pop("operatorId", UNSET)

        _original_deadline = d.pop("originalDeadline", UNSET)
        original_deadline: datetime.datetime | Unset
        if isinstance(_original_deadline, Unset):
            original_deadline = UNSET
        else:
            original_deadline = datetime.datetime.fromisoformat(_original_deadline)

        task_id = d.pop("taskId", UNSET)

        task_history_view = cls(
            event_type=event_type,
            to_status=to_status,
            created_at=created_at,
            from_status=from_status,
            id=id,
            negotiation_id=negotiation_id,
            new_deadline=new_deadline,
            note=note,
            operator_id=operator_id,
            original_deadline=original_deadline,
            task_id=task_id,
        )

        task_history_view.additional_properties = d
        return task_history_view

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
