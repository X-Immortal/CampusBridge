from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.task_overview_item_my_role import TaskOverviewItemMyRole
from ..models.task_overview_item_next_action import TaskOverviewItemNextAction
from ..models.task_overview_item_reward_type import TaskOverviewItemRewardType
from ..models.task_overview_item_task_status import TaskOverviewItemTaskStatus

T = TypeVar("T", bound="TaskOverviewItem")


@_attrs_define
class TaskOverviewItem:
    """
    Attributes:
        cancellation_at (datetime.datetime | None):
        candidate_count (int):
        deadline (datetime.datetime):
        delivery_deadline (datetime.datetime):
        due_at (datetime.datetime):
        my_role (TaskOverviewItemMyRole):
        negotiation_id (None | UUID):
        next_action (TaskOverviewItemNextAction):
        peer_id (None | UUID):
        peer_name (None | str):
        proof_id (None | UUID):
        reward_amount (int | None):
        reward_description (None | str):
        reward_type (TaskOverviewItemRewardType): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        submitted_at (datetime.datetime | None):
        task_id (UUID):
        task_status (TaskOverviewItemTaskStatus): 任务状态
        title (str):
        updated_at (datetime.datetime):
    """

    cancellation_at: datetime.datetime | None
    candidate_count: int
    deadline: datetime.datetime
    delivery_deadline: datetime.datetime
    due_at: datetime.datetime
    my_role: TaskOverviewItemMyRole
    negotiation_id: None | UUID
    next_action: TaskOverviewItemNextAction
    peer_id: None | UUID
    peer_name: None | str
    proof_id: None | UUID
    reward_amount: int | None
    reward_description: None | str
    reward_type: TaskOverviewItemRewardType
    submitted_at: datetime.datetime | None
    task_id: UUID
    task_status: TaskOverviewItemTaskStatus
    title: str
    updated_at: datetime.datetime
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        cancellation_at: None | str
        if isinstance(self.cancellation_at, datetime.datetime):
            cancellation_at = self.cancellation_at.isoformat()
        else:
            cancellation_at = self.cancellation_at

        candidate_count = self.candidate_count

        deadline = self.deadline.isoformat()

        delivery_deadline = self.delivery_deadline.isoformat()

        due_at = self.due_at.isoformat()

        my_role = self.my_role.value

        negotiation_id: None | str
        if isinstance(self.negotiation_id, UUID):
            negotiation_id = str(self.negotiation_id)
        else:
            negotiation_id = self.negotiation_id

        next_action = self.next_action.value

        peer_id: None | str
        if isinstance(self.peer_id, UUID):
            peer_id = str(self.peer_id)
        else:
            peer_id = self.peer_id

        peer_name: None | str
        peer_name = self.peer_name

        proof_id: None | str
        if isinstance(self.proof_id, UUID):
            proof_id = str(self.proof_id)
        else:
            proof_id = self.proof_id

        reward_amount: int | None
        reward_amount = self.reward_amount

        reward_description: None | str
        reward_description = self.reward_description

        reward_type = self.reward_type.value

        submitted_at: None | str
        if isinstance(self.submitted_at, datetime.datetime):
            submitted_at = self.submitted_at.isoformat()
        else:
            submitted_at = self.submitted_at

        task_id = str(self.task_id)

        task_status = self.task_status.value

        title = self.title

        updated_at = self.updated_at.isoformat()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "cancellationAt": cancellation_at,
                "candidateCount": candidate_count,
                "deadline": deadline,
                "deliveryDeadline": delivery_deadline,
                "dueAt": due_at,
                "myRole": my_role,
                "negotiationId": negotiation_id,
                "nextAction": next_action,
                "peerId": peer_id,
                "peerName": peer_name,
                "proofId": proof_id,
                "rewardAmount": reward_amount,
                "rewardDescription": reward_description,
                "rewardType": reward_type,
                "submittedAt": submitted_at,
                "taskId": task_id,
                "taskStatus": task_status,
                "title": title,
                "updatedAt": updated_at,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)

        def _parse_cancellation_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                cancellation_at_type_0 = datetime.datetime.fromisoformat(data)

                return cancellation_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        cancellation_at = _parse_cancellation_at(d.pop("cancellationAt"))

        candidate_count = d.pop("candidateCount")

        deadline = datetime.datetime.fromisoformat(d.pop("deadline"))

        delivery_deadline = datetime.datetime.fromisoformat(d.pop("deliveryDeadline"))

        due_at = datetime.datetime.fromisoformat(d.pop("dueAt"))

        my_role = TaskOverviewItemMyRole(d.pop("myRole"))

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

        next_action = TaskOverviewItemNextAction(d.pop("nextAction"))

        def _parse_peer_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                peer_id_type_0 = UUID(data)

                return peer_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        peer_id = _parse_peer_id(d.pop("peerId"))

        def _parse_peer_name(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        peer_name = _parse_peer_name(d.pop("peerName"))

        def _parse_proof_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                proof_id_type_0 = UUID(data)

                return proof_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        proof_id = _parse_proof_id(d.pop("proofId"))

        def _parse_reward_amount(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        reward_amount = _parse_reward_amount(d.pop("rewardAmount"))

        def _parse_reward_description(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        reward_description = _parse_reward_description(d.pop("rewardDescription"))

        reward_type = TaskOverviewItemRewardType(d.pop("rewardType"))

        def _parse_submitted_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                submitted_at_type_0 = datetime.datetime.fromisoformat(data)

                return submitted_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        submitted_at = _parse_submitted_at(d.pop("submittedAt"))

        task_id = UUID(d.pop("taskId"))

        task_status = TaskOverviewItemTaskStatus(d.pop("taskStatus"))

        title = d.pop("title")

        updated_at = datetime.datetime.fromisoformat(d.pop("updatedAt"))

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
