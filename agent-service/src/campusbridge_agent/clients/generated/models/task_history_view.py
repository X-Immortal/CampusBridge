from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.task_history_view_event_type import TaskHistoryViewEventType
from ..models.task_history_view_to_status import TaskHistoryViewToStatus
from ..models.task_status import TaskStatus

T = TypeVar("T", bound="TaskHistoryView")


@_attrs_define
class TaskHistoryView:
    """任务的状态流转记录

    Attributes:
        created_at (datetime.datetime):
        event_type (TaskHistoryViewEventType):
        from_status (None | TaskStatus): 首次发布时为空
        id (UUID):
        negotiation_id (None | UUID):
        new_deadline (datetime.datetime | None):
        note (None | str):
        operator_id (None | UUID):
        original_deadline (datetime.datetime | None):
        task_id (UUID):
        to_status (TaskHistoryViewToStatus): 任务状态
    """

    created_at: datetime.datetime
    event_type: TaskHistoryViewEventType
    from_status: None | TaskStatus
    id: UUID
    negotiation_id: None | UUID
    new_deadline: datetime.datetime | None
    note: None | str
    operator_id: None | UUID
    original_deadline: datetime.datetime | None
    task_id: UUID
    to_status: TaskHistoryViewToStatus
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at = self.created_at.isoformat()

        event_type = self.event_type.value

        from_status: None | str
        if isinstance(self.from_status, TaskStatus):
            from_status = self.from_status.value
        else:
            from_status = self.from_status

        id = str(self.id)

        negotiation_id: None | str
        if isinstance(self.negotiation_id, UUID):
            negotiation_id = str(self.negotiation_id)
        else:
            negotiation_id = self.negotiation_id

        new_deadline: None | str
        if isinstance(self.new_deadline, datetime.datetime):
            new_deadline = self.new_deadline.isoformat()
        else:
            new_deadline = self.new_deadline

        note: None | str
        note = self.note

        operator_id: None | str
        if isinstance(self.operator_id, UUID):
            operator_id = str(self.operator_id)
        else:
            operator_id = self.operator_id

        original_deadline: None | str
        if isinstance(self.original_deadline, datetime.datetime):
            original_deadline = self.original_deadline.isoformat()
        else:
            original_deadline = self.original_deadline

        task_id = str(self.task_id)

        to_status = self.to_status.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "createdAt": created_at,
                "eventType": event_type,
                "fromStatus": from_status,
                "id": id,
                "negotiationId": negotiation_id,
                "newDeadline": new_deadline,
                "note": note,
                "operatorId": operator_id,
                "originalDeadline": original_deadline,
                "taskId": task_id,
                "toStatus": to_status,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        event_type = TaskHistoryViewEventType(d.pop("eventType"))

        def _parse_from_status(data: object) -> None | TaskStatus:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                from_status_type_0 = TaskStatus(data)

                return from_status_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | TaskStatus, data)

        from_status = _parse_from_status(d.pop("fromStatus"))

        id = UUID(d.pop("id"))

        def _parse_negotiation_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                negotiation_id_type_0 = UUID(data)

                return negotiation_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        negotiation_id = _parse_negotiation_id(d.pop("negotiationId"))

        def _parse_new_deadline(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                new_deadline_type_0 = datetime.datetime.fromisoformat(data)

                return new_deadline_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        new_deadline = _parse_new_deadline(d.pop("newDeadline"))

        def _parse_note(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        note = _parse_note(d.pop("note"))

        def _parse_operator_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                operator_id_type_0 = UUID(data)

                return operator_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        operator_id = _parse_operator_id(d.pop("operatorId"))

        def _parse_original_deadline(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                original_deadline_type_0 = datetime.datetime.fromisoformat(data)

                return original_deadline_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        original_deadline = _parse_original_deadline(d.pop("originalDeadline"))

        task_id = UUID(d.pop("taskId"))

        to_status = TaskHistoryViewToStatus(d.pop("toStatus"))

        task_history_view = cls(
            created_at=created_at,
            event_type=event_type,
            from_status=from_status,
            id=id,
            negotiation_id=negotiation_id,
            new_deadline=new_deadline,
            note=note,
            operator_id=operator_id,
            original_deadline=original_deadline,
            task_id=task_id,
            to_status=to_status,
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
