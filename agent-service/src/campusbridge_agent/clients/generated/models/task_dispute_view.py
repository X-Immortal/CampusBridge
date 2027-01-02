from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.dispute_ruling import DisputeRuling
from ..models.task_dispute_view_status import TaskDisputeViewStatus
from ..models.task_role import TaskRole
from ..models.task_status import TaskStatus

T = TypeVar("T", bound="TaskDisputeView")


@_attrs_define
class TaskDisputeView:
    """履约争议。管理列表仅返回摘要，发起人、发起角色和原因均为 null

    Attributes:
        created_at (datetime.datetime):
        handled_at (datetime.datetime | None):
        handler_id (None | UUID):
        id (UUID):
        initiator_id (None | UUID):
        initiator_role (None | TaskRole):
        reason (None | str):
        ruling (DisputeRuling | None):
        ruling_note (None | str):
        status (TaskDisputeViewStatus):
        task_id (UUID):
        task_status (None | TaskStatus):
    """

    created_at: datetime.datetime
    handled_at: datetime.datetime | None
    handler_id: None | UUID
    id: UUID
    initiator_id: None | UUID
    initiator_role: None | TaskRole
    reason: None | str
    ruling: DisputeRuling | None
    ruling_note: None | str
    status: TaskDisputeViewStatus
    task_id: UUID
    task_status: None | TaskStatus
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at = self.created_at.isoformat()

        handled_at: None | str
        if isinstance(self.handled_at, datetime.datetime):
            handled_at = self.handled_at.isoformat()
        else:
            handled_at = self.handled_at

        handler_id: None | str
        if isinstance(self.handler_id, UUID):
            handler_id = str(self.handler_id)
        else:
            handler_id = self.handler_id

        id = str(self.id)

        initiator_id: None | str
        if isinstance(self.initiator_id, UUID):
            initiator_id = str(self.initiator_id)
        else:
            initiator_id = self.initiator_id

        initiator_role: None | str
        if isinstance(self.initiator_role, TaskRole):
            initiator_role = self.initiator_role.value
        else:
            initiator_role = self.initiator_role

        reason: None | str
        reason = self.reason

        ruling: None | str
        if isinstance(self.ruling, DisputeRuling):
            ruling = self.ruling.value
        else:
            ruling = self.ruling

        ruling_note: None | str
        ruling_note = self.ruling_note

        status = self.status.value

        task_id = str(self.task_id)

        task_status: None | str
        if isinstance(self.task_status, TaskStatus):
            task_status = self.task_status.value
        else:
            task_status = self.task_status

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "createdAt": created_at,
                "handledAt": handled_at,
                "handlerId": handler_id,
                "id": id,
                "initiatorId": initiator_id,
                "initiatorRole": initiator_role,
                "reason": reason,
                "ruling": ruling,
                "rulingNote": ruling_note,
                "status": status,
                "taskId": task_id,
                "taskStatus": task_status,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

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

        def _parse_handler_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                handler_id_type_0 = UUID(data)

                return handler_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        handler_id = _parse_handler_id(d.pop("handlerId"))

        id = UUID(d.pop("id"))

        def _parse_initiator_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                initiator_id_type_0 = UUID(data)

                return initiator_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        initiator_id = _parse_initiator_id(d.pop("initiatorId"))

        def _parse_initiator_role(data: object) -> None | TaskRole:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                initiator_role_type_0 = TaskRole(data)

                return initiator_role_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | TaskRole, data)

        initiator_role = _parse_initiator_role(d.pop("initiatorRole"))

        def _parse_reason(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        reason = _parse_reason(d.pop("reason"))

        def _parse_ruling(data: object) -> DisputeRuling | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                ruling_type_0 = DisputeRuling(data)

                return ruling_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(DisputeRuling | None, data)

        ruling = _parse_ruling(d.pop("ruling"))

        def _parse_ruling_note(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        ruling_note = _parse_ruling_note(d.pop("rulingNote"))

        status = TaskDisputeViewStatus(d.pop("status"))

        task_id = UUID(d.pop("taskId"))

        def _parse_task_status(data: object) -> None | TaskStatus:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                task_status_type_0 = TaskStatus(data)

                return task_status_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | TaskStatus, data)

        task_status = _parse_task_status(d.pop("taskStatus"))

        task_dispute_view = cls(
            created_at=created_at,
            handled_at=handled_at,
            handler_id=handler_id,
            id=id,
            initiator_id=initiator_id,
            initiator_role=initiator_role,
            reason=reason,
            ruling=ruling,
            ruling_note=ruling_note,
            status=status,
            task_id=task_id,
            task_status=task_status,
        )

        task_dispute_view.additional_properties = d
        return task_dispute_view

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
