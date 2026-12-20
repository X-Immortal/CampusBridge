from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.task_dispute_view_initiator_role import TaskDisputeViewInitiatorRole
from ..models.task_dispute_view_ruling import TaskDisputeViewRuling
from ..models.task_dispute_view_status import TaskDisputeViewStatus
from ..models.task_dispute_view_task_status import TaskDisputeViewTaskStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="TaskDisputeView")


@_attrs_define
class TaskDisputeView:
    """
    Attributes:
        created_at (datetime.datetime | Unset):
        handled_at (datetime.datetime | Unset):
        handler_id (int | Unset):
        id (int | Unset):
        initiator_id (int | Unset):
        initiator_role (TaskDisputeViewInitiatorRole | Unset):
        reason (str | Unset):
        ruling (TaskDisputeViewRuling | Unset): 履约争议裁决结果
        ruling_note (str | Unset):
        status (TaskDisputeViewStatus | Unset):
        task_id (int | Unset):
        task_status (TaskDisputeViewTaskStatus | Unset): 任务状态
    """

    created_at: datetime.datetime | Unset = UNSET
    handled_at: datetime.datetime | Unset = UNSET
    handler_id: int | Unset = UNSET
    id: int | Unset = UNSET
    initiator_id: int | Unset = UNSET
    initiator_role: TaskDisputeViewInitiatorRole | Unset = UNSET
    reason: str | Unset = UNSET
    ruling: TaskDisputeViewRuling | Unset = UNSET
    ruling_note: str | Unset = UNSET
    status: TaskDisputeViewStatus | Unset = UNSET
    task_id: int | Unset = UNSET
    task_status: TaskDisputeViewTaskStatus | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        handled_at: str | Unset = UNSET
        if not isinstance(self.handled_at, Unset):
            handled_at = self.handled_at.isoformat()

        handler_id = self.handler_id

        id = self.id

        initiator_id = self.initiator_id

        initiator_role: str | Unset = UNSET
        if not isinstance(self.initiator_role, Unset):
            initiator_role = self.initiator_role.value

        reason = self.reason

        ruling: str | Unset = UNSET
        if not isinstance(self.ruling, Unset):
            ruling = self.ruling.value

        ruling_note = self.ruling_note

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        task_id = self.task_id

        task_status: str | Unset = UNSET
        if not isinstance(self.task_status, Unset):
            task_status = self.task_status.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if handled_at is not UNSET:
            field_dict["handledAt"] = handled_at
        if handler_id is not UNSET:
            field_dict["handlerId"] = handler_id
        if id is not UNSET:
            field_dict["id"] = id
        if initiator_id is not UNSET:
            field_dict["initiatorId"] = initiator_id
        if initiator_role is not UNSET:
            field_dict["initiatorRole"] = initiator_role
        if reason is not UNSET:
            field_dict["reason"] = reason
        if ruling is not UNSET:
            field_dict["ruling"] = ruling
        if ruling_note is not UNSET:
            field_dict["rulingNote"] = ruling_note
        if status is not UNSET:
            field_dict["status"] = status
        if task_id is not UNSET:
            field_dict["taskId"] = task_id
        if task_status is not UNSET:
            field_dict["taskStatus"] = task_status

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        _handled_at = d.pop("handledAt", UNSET)
        handled_at: datetime.datetime | Unset
        if isinstance(_handled_at, Unset):
            handled_at = UNSET
        else:
            handled_at = datetime.datetime.fromisoformat(_handled_at)

        handler_id = d.pop("handlerId", UNSET)

        id = d.pop("id", UNSET)

        initiator_id = d.pop("initiatorId", UNSET)

        _initiator_role = d.pop("initiatorRole", UNSET)
        initiator_role: TaskDisputeViewInitiatorRole | Unset
        if isinstance(_initiator_role, Unset):
            initiator_role = UNSET
        else:
            initiator_role = TaskDisputeViewInitiatorRole(_initiator_role)

        reason = d.pop("reason", UNSET)

        _ruling = d.pop("ruling", UNSET)
        ruling: TaskDisputeViewRuling | Unset
        if isinstance(_ruling, Unset):
            ruling = UNSET
        else:
            ruling = TaskDisputeViewRuling(_ruling)

        ruling_note = d.pop("rulingNote", UNSET)

        _status = d.pop("status", UNSET)
        status: TaskDisputeViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = TaskDisputeViewStatus(_status)

        task_id = d.pop("taskId", UNSET)

        _task_status = d.pop("taskStatus", UNSET)
        task_status: TaskDisputeViewTaskStatus | Unset
        if isinstance(_task_status, Unset):
            task_status = UNSET
        else:
            task_status = TaskDisputeViewTaskStatus(_task_status)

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
