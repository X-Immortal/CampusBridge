from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.task_overview_item_my_role import TaskOverviewItemMyRole
from ..models.task_overview_item_next_action import TaskOverviewItemNextAction
from ..models.task_overview_item_reward_type import TaskOverviewItemRewardType
from ..models.task_overview_item_task_status import TaskOverviewItemTaskStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="TaskOverviewItem")


@_attrs_define
class TaskOverviewItem:
    """
    Attributes:
        cancellation_at (datetime.datetime | Unset):
        candidate_count (int | Unset):
        deadline (datetime.datetime | Unset):
        delivery_deadline (datetime.datetime | Unset):
        due_at (datetime.datetime | Unset):
        my_role (TaskOverviewItemMyRole | Unset):
        negotiation_id (int | Unset):
        next_action (TaskOverviewItemNextAction | Unset):
        peer_id (int | Unset):
        peer_name (str | Unset):
        proof_id (int | Unset):
        reward_amount (int | Unset):
        reward_description (str | Unset):
        reward_type (TaskOverviewItemRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        submitted_at (datetime.datetime | Unset):
        task_id (int | Unset):
        task_status (TaskOverviewItemTaskStatus | Unset): 任务状态
        title (str | Unset):
        updated_at (datetime.datetime | Unset):
    """

    cancellation_at: datetime.datetime | Unset = UNSET
    candidate_count: int | Unset = UNSET
    deadline: datetime.datetime | Unset = UNSET
    delivery_deadline: datetime.datetime | Unset = UNSET
    due_at: datetime.datetime | Unset = UNSET
    my_role: TaskOverviewItemMyRole | Unset = UNSET
    negotiation_id: int | Unset = UNSET
    next_action: TaskOverviewItemNextAction | Unset = UNSET
    peer_id: int | Unset = UNSET
    peer_name: str | Unset = UNSET
    proof_id: int | Unset = UNSET
    reward_amount: int | Unset = UNSET
    reward_description: str | Unset = UNSET
    reward_type: TaskOverviewItemRewardType | Unset = UNSET
    submitted_at: datetime.datetime | Unset = UNSET
    task_id: int | Unset = UNSET
    task_status: TaskOverviewItemTaskStatus | Unset = UNSET
    title: str | Unset = UNSET
    updated_at: datetime.datetime | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        cancellation_at: str | Unset = UNSET
        if not isinstance(self.cancellation_at, Unset):
            cancellation_at = self.cancellation_at.isoformat()

        candidate_count = self.candidate_count

        deadline: str | Unset = UNSET
        if not isinstance(self.deadline, Unset):
            deadline = self.deadline.isoformat()

        delivery_deadline: str | Unset = UNSET
        if not isinstance(self.delivery_deadline, Unset):
            delivery_deadline = self.delivery_deadline.isoformat()

        due_at: str | Unset = UNSET
        if not isinstance(self.due_at, Unset):
            due_at = self.due_at.isoformat()

        my_role: str | Unset = UNSET
        if not isinstance(self.my_role, Unset):
            my_role = self.my_role.value

        negotiation_id = self.negotiation_id

        next_action: str | Unset = UNSET
        if not isinstance(self.next_action, Unset):
            next_action = self.next_action.value

        peer_id = self.peer_id

        peer_name = self.peer_name

        proof_id = self.proof_id

        reward_amount = self.reward_amount

        reward_description = self.reward_description

        reward_type: str | Unset = UNSET
        if not isinstance(self.reward_type, Unset):
            reward_type = self.reward_type.value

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
        if cancellation_at is not UNSET:
            field_dict["cancellationAt"] = cancellation_at
        if candidate_count is not UNSET:
            field_dict["candidateCount"] = candidate_count
        if deadline is not UNSET:
            field_dict["deadline"] = deadline
        if delivery_deadline is not UNSET:
            field_dict["deliveryDeadline"] = delivery_deadline
        if due_at is not UNSET:
            field_dict["dueAt"] = due_at
        if my_role is not UNSET:
            field_dict["myRole"] = my_role
        if negotiation_id is not UNSET:
            field_dict["negotiationId"] = negotiation_id
        if next_action is not UNSET:
            field_dict["nextAction"] = next_action
        if peer_id is not UNSET:
            field_dict["peerId"] = peer_id
        if peer_name is not UNSET:
            field_dict["peerName"] = peer_name
        if proof_id is not UNSET:
            field_dict["proofId"] = proof_id
        if reward_amount is not UNSET:
            field_dict["rewardAmount"] = reward_amount
        if reward_description is not UNSET:
            field_dict["rewardDescription"] = reward_description
        if reward_type is not UNSET:
            field_dict["rewardType"] = reward_type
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
        _cancellation_at = d.pop("cancellationAt", UNSET)
        cancellation_at: datetime.datetime | Unset
        if isinstance(_cancellation_at, Unset):
            cancellation_at = UNSET
        else:
            cancellation_at = datetime.datetime.fromisoformat(_cancellation_at)

        candidate_count = d.pop("candidateCount", UNSET)

        _deadline = d.pop("deadline", UNSET)
        deadline: datetime.datetime | Unset
        if isinstance(_deadline, Unset):
            deadline = UNSET
        else:
            deadline = datetime.datetime.fromisoformat(_deadline)

        _delivery_deadline = d.pop("deliveryDeadline", UNSET)
        delivery_deadline: datetime.datetime | Unset
        if isinstance(_delivery_deadline, Unset):
            delivery_deadline = UNSET
        else:
            delivery_deadline = datetime.datetime.fromisoformat(_delivery_deadline)

        _due_at = d.pop("dueAt", UNSET)
        due_at: datetime.datetime | Unset
        if isinstance(_due_at, Unset):
            due_at = UNSET
        else:
            due_at = datetime.datetime.fromisoformat(_due_at)

        _my_role = d.pop("myRole", UNSET)
        my_role: TaskOverviewItemMyRole | Unset
        if isinstance(_my_role, Unset):
            my_role = UNSET
        else:
            my_role = TaskOverviewItemMyRole(_my_role)

        negotiation_id = d.pop("negotiationId", UNSET)

        _next_action = d.pop("nextAction", UNSET)
        next_action: TaskOverviewItemNextAction | Unset
        if isinstance(_next_action, Unset):
            next_action = UNSET
        else:
            next_action = TaskOverviewItemNextAction(_next_action)

        peer_id = d.pop("peerId", UNSET)

        peer_name = d.pop("peerName", UNSET)

        proof_id = d.pop("proofId", UNSET)

        reward_amount = d.pop("rewardAmount", UNSET)

        reward_description = d.pop("rewardDescription", UNSET)

        _reward_type = d.pop("rewardType", UNSET)
        reward_type: TaskOverviewItemRewardType | Unset
        if isinstance(_reward_type, Unset):
            reward_type = UNSET
        else:
            reward_type = TaskOverviewItemRewardType(_reward_type)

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
            cancellation_at=cancellation_at,
            candidate_count=candidate_count,
            deadline=deadline,
            delivery_deadline=delivery_deadline,
            due_at=due_at,
            my_role=my_role,
            negotiation_id=negotiation_id,
            next_action=next_action,
            peer_id=peer_id,
            peer_name=peer_name,
            proof_id=proof_id,
            reward_amount=reward_amount,
            reward_description=reward_description,
            reward_type=reward_type,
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
