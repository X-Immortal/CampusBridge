from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.task_overview_item_fulfillment_status import (
    TaskOverviewItemFulfillmentStatus,
)
from ..models.task_overview_item_my_role import TaskOverviewItemMyRole
from ..models.task_overview_item_next_action import TaskOverviewItemNextAction
from ..models.task_overview_item_task_status import TaskOverviewItemTaskStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="TaskOverviewItem")


@_attrs_define
class TaskOverviewItem:
    """当前账号参与的任务及下一步操作

    Attributes:
        candidate_count (int | Unset):
        confirmation_timeout_reminded_at (datetime.datetime | Unset):
        deadline (datetime.datetime | Unset):
        due_at (datetime.datetime | Unset): 选人截止时间或提醒后可自动验收的起始时间
        fulfillment_id (int | Unset):
        fulfillment_status (TaskOverviewItemFulfillmentStatus | Unset): 单次履约状态
        my_role (TaskOverviewItemMyRole | Unset):
        next_action (TaskOverviewItemNextAction | Unset):
        peer_id (int | Unset):
        peer_name (str | Unset):
        submitted_at (datetime.datetime | Unset):
        task_id (int | Unset):
        task_status (TaskOverviewItemTaskStatus | Unset): 任务发布与招募状态
        title (str | Unset):
        updated_at (datetime.datetime | Unset):
    """

    candidate_count: int | Unset = UNSET
    confirmation_timeout_reminded_at: datetime.datetime | Unset = UNSET
    deadline: datetime.datetime | Unset = UNSET
    due_at: datetime.datetime | Unset = UNSET
    fulfillment_id: int | Unset = UNSET
    fulfillment_status: TaskOverviewItemFulfillmentStatus | Unset = UNSET
    my_role: TaskOverviewItemMyRole | Unset = UNSET
    next_action: TaskOverviewItemNextAction | Unset = UNSET
    peer_id: int | Unset = UNSET
    peer_name: str | Unset = UNSET
    submitted_at: datetime.datetime | Unset = UNSET
    task_id: int | Unset = UNSET
    task_status: TaskOverviewItemTaskStatus | Unset = UNSET
    title: str | Unset = UNSET
    updated_at: datetime.datetime | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        candidate_count = self.candidate_count

        confirmation_timeout_reminded_at: str | Unset = UNSET
        if not isinstance(self.confirmation_timeout_reminded_at, Unset):
            confirmation_timeout_reminded_at = (
                self.confirmation_timeout_reminded_at.isoformat()
            )

        deadline: str | Unset = UNSET
        if not isinstance(self.deadline, Unset):
            deadline = self.deadline.isoformat()

        due_at: str | Unset = UNSET
        if not isinstance(self.due_at, Unset):
            due_at = self.due_at.isoformat()

        fulfillment_id = self.fulfillment_id

        fulfillment_status: str | Unset = UNSET
        if not isinstance(self.fulfillment_status, Unset):
            fulfillment_status = self.fulfillment_status.value

        my_role: str | Unset = UNSET
        if not isinstance(self.my_role, Unset):
            my_role = self.my_role.value

        next_action: str | Unset = UNSET
        if not isinstance(self.next_action, Unset):
            next_action = self.next_action.value

        peer_id = self.peer_id

        peer_name = self.peer_name

        submitted_at: str | Unset = UNSET
        if not isinstance(self.submitted_at, Unset):
            submitted_at = self.submitted_at.isoformat()

        task_id = self.task_id

        task_status: str | Unset = UNSET
        if not isinstance(self.task_status, Unset):
            task_status = self.task_status.value

        title = self.title

        updated_at: str | Unset = UNSET
        if not isinstance(self.updated_at, Unset):
            updated_at = self.updated_at.isoformat()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if candidate_count is not UNSET:
            field_dict["candidateCount"] = candidate_count
        if confirmation_timeout_reminded_at is not UNSET:
            field_dict["confirmationTimeoutRemindedAt"] = (
                confirmation_timeout_reminded_at
            )
        if deadline is not UNSET:
            field_dict["deadline"] = deadline
        if due_at is not UNSET:
            field_dict["dueAt"] = due_at
        if fulfillment_id is not UNSET:
            field_dict["fulfillmentId"] = fulfillment_id
        if fulfillment_status is not UNSET:
            field_dict["fulfillmentStatus"] = fulfillment_status
        if my_role is not UNSET:
            field_dict["myRole"] = my_role
        if next_action is not UNSET:
            field_dict["nextAction"] = next_action
        if peer_id is not UNSET:
            field_dict["peerId"] = peer_id
        if peer_name is not UNSET:
            field_dict["peerName"] = peer_name
        if submitted_at is not UNSET:
            field_dict["submittedAt"] = submitted_at
        if task_id is not UNSET:
            field_dict["taskId"] = task_id
        if task_status is not UNSET:
            field_dict["taskStatus"] = task_status
        if title is not UNSET:
            field_dict["title"] = title
        if updated_at is not UNSET:
            field_dict["updatedAt"] = updated_at

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        candidate_count = d.pop("candidateCount", UNSET)

        _confirmation_timeout_reminded_at = d.pop(
            "confirmationTimeoutRemindedAt", UNSET
        )
        confirmation_timeout_reminded_at: datetime.datetime | Unset
        if isinstance(_confirmation_timeout_reminded_at, Unset):
            confirmation_timeout_reminded_at = UNSET
        else:
            confirmation_timeout_reminded_at = datetime.datetime.fromisoformat(
                _confirmation_timeout_reminded_at
            )

        _deadline = d.pop("deadline", UNSET)
        deadline: datetime.datetime | Unset
        if isinstance(_deadline, Unset):
            deadline = UNSET
        else:
            deadline = datetime.datetime.fromisoformat(_deadline)

        _due_at = d.pop("dueAt", UNSET)
        due_at: datetime.datetime | Unset
        if isinstance(_due_at, Unset):
            due_at = UNSET
        else:
            due_at = datetime.datetime.fromisoformat(_due_at)

        fulfillment_id = d.pop("fulfillmentId", UNSET)

        _fulfillment_status = d.pop("fulfillmentStatus", UNSET)
        fulfillment_status: TaskOverviewItemFulfillmentStatus | Unset
        if isinstance(_fulfillment_status, Unset):
            fulfillment_status = UNSET
        else:
            fulfillment_status = TaskOverviewItemFulfillmentStatus(_fulfillment_status)

        _my_role = d.pop("myRole", UNSET)
        my_role: TaskOverviewItemMyRole | Unset
        if isinstance(_my_role, Unset):
            my_role = UNSET
        else:
            my_role = TaskOverviewItemMyRole(_my_role)

        _next_action = d.pop("nextAction", UNSET)
        next_action: TaskOverviewItemNextAction | Unset
        if isinstance(_next_action, Unset):
            next_action = UNSET
        else:
            next_action = TaskOverviewItemNextAction(_next_action)

        peer_id = d.pop("peerId", UNSET)

        peer_name = d.pop("peerName", UNSET)

        _submitted_at = d.pop("submittedAt", UNSET)
        submitted_at: datetime.datetime | Unset
        if isinstance(_submitted_at, Unset):
            submitted_at = UNSET
        else:
            submitted_at = datetime.datetime.fromisoformat(_submitted_at)

        task_id = d.pop("taskId", UNSET)

        _task_status = d.pop("taskStatus", UNSET)
        task_status: TaskOverviewItemTaskStatus | Unset
        if isinstance(_task_status, Unset):
            task_status = UNSET
        else:
            task_status = TaskOverviewItemTaskStatus(_task_status)

        title = d.pop("title", UNSET)

        _updated_at = d.pop("updatedAt", UNSET)
        updated_at: datetime.datetime | Unset
        if isinstance(_updated_at, Unset):
            updated_at = UNSET
        else:
            updated_at = datetime.datetime.fromisoformat(_updated_at)

        task_overview_item = cls(
            candidate_count=candidate_count,
            confirmation_timeout_reminded_at=confirmation_timeout_reminded_at,
            deadline=deadline,
            due_at=due_at,
            fulfillment_id=fulfillment_id,
            fulfillment_status=fulfillment_status,
            my_role=my_role,
            next_action=next_action,
            peer_id=peer_id,
            peer_name=peer_name,
            submitted_at=submitted_at,
            task_id=task_id,
            task_status=task_status,
            title=title,
            updated_at=updated_at,
        )

        task_overview_item.additional_properties = d
        return task_overview_item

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
