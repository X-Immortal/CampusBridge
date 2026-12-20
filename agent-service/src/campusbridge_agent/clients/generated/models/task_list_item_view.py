from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.task_list_item_view_campus import TaskListItemViewCampus
from ..models.task_list_item_view_cancellation_reason import (
    TaskListItemViewCancellationReason,
)
from ..models.task_list_item_view_category import TaskListItemViewCategory
from ..models.task_list_item_view_matching_mode import TaskListItemViewMatchingMode
from ..models.task_list_item_view_reward_type import TaskListItemViewRewardType
from ..models.task_list_item_view_status import TaskListItemViewStatus
from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.task_reputation import TaskReputation


T = TypeVar("T", bound="TaskListItemView")


@_attrs_define
class TaskListItemView:
    """任务摘要和双方合作统计

    Attributes:
        accepted_at (datetime.datetime | Unset):
        campus (TaskListItemViewCampus | Unset):
        cancellation_reason (TaskListItemViewCancellationReason | Unset):
        cancelled_at (datetime.datetime | Unset):
        candidate_count (int | Unset):
        category (TaskListItemViewCategory | Unset): 任务品类
        completed_at (datetime.datetime | Unset):
        completion_standard (str | Unset):
        created_at (datetime.datetime | Unset):
        deadline (datetime.datetime | Unset):
        delivery_deadline (datetime.datetime | Unset):
        delivery_location (str | Unset):
        description (str | Unset):
        id (int | Unset):
        location (str | Unset):
        matching_mode (TaskListItemViewMatchingMode | Unset): 接单模式
        provider_id (int | Unset):
        provider_name (str | Unset):
        provider_reputation (TaskReputation | Unset):
        rejection_reason (str | Unset):
        requester_id (int | Unset):
        requester_name (str | Unset):
        requester_reputation (TaskReputation | Unset):
        requires_proof (bool | Unset):
        reward_amount (int | Unset): 线上支付报酬金额（元）
        reward_description (str | Unset):
        reward_type (TaskListItemViewRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        route_hint (str | Unset):
        status (TaskListItemViewStatus | Unset): 任务状态
        terms_version (int | Unset):
        title (str | Unset):
        updated_at (datetime.datetime | Unset):
    """

    accepted_at: datetime.datetime | Unset = UNSET
    campus: TaskListItemViewCampus | Unset = UNSET
    cancellation_reason: TaskListItemViewCancellationReason | Unset = UNSET
    cancelled_at: datetime.datetime | Unset = UNSET
    candidate_count: int | Unset = UNSET
    category: TaskListItemViewCategory | Unset = UNSET
    completed_at: datetime.datetime | Unset = UNSET
    completion_standard: str | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    deadline: datetime.datetime | Unset = UNSET
    delivery_deadline: datetime.datetime | Unset = UNSET
    delivery_location: str | Unset = UNSET
    description: str | Unset = UNSET
    id: int | Unset = UNSET
    location: str | Unset = UNSET
    matching_mode: TaskListItemViewMatchingMode | Unset = UNSET
    provider_id: int | Unset = UNSET
    provider_name: str | Unset = UNSET
    provider_reputation: TaskReputation | Unset = UNSET
    rejection_reason: str | Unset = UNSET
    requester_id: int | Unset = UNSET
    requester_name: str | Unset = UNSET
    requester_reputation: TaskReputation | Unset = UNSET
    requires_proof: bool | Unset = UNSET
    reward_amount: int | Unset = UNSET
    reward_description: str | Unset = UNSET
    reward_type: TaskListItemViewRewardType | Unset = UNSET
    route_hint: str | Unset = UNSET
    status: TaskListItemViewStatus | Unset = UNSET
    terms_version: int | Unset = UNSET
    title: str | Unset = UNSET
    updated_at: datetime.datetime | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        accepted_at: str | Unset = UNSET
        if not isinstance(self.accepted_at, Unset):
            accepted_at = self.accepted_at.isoformat()

        campus: str | Unset = UNSET
        if not isinstance(self.campus, Unset):
            campus = self.campus.value

        cancellation_reason: str | Unset = UNSET
        if not isinstance(self.cancellation_reason, Unset):
            cancellation_reason = self.cancellation_reason.value

        cancelled_at: str | Unset = UNSET
        if not isinstance(self.cancelled_at, Unset):
            cancelled_at = self.cancelled_at.isoformat()

        candidate_count = self.candidate_count

        category: str | Unset = UNSET
        if not isinstance(self.category, Unset):
            category = self.category.value

        completed_at: str | Unset = UNSET
        if not isinstance(self.completed_at, Unset):
            completed_at = self.completed_at.isoformat()

        completion_standard = self.completion_standard

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        deadline: str | Unset = UNSET
        if not isinstance(self.deadline, Unset):
            deadline = self.deadline.isoformat()

        delivery_deadline: str | Unset = UNSET
        if not isinstance(self.delivery_deadline, Unset):
            delivery_deadline = self.delivery_deadline.isoformat()

        delivery_location = self.delivery_location

        description = self.description

        id = self.id

        location = self.location

        matching_mode: str | Unset = UNSET
        if not isinstance(self.matching_mode, Unset):
            matching_mode = self.matching_mode.value

        provider_id = self.provider_id

        provider_name = self.provider_name

        provider_reputation: dict[str, Any] | Unset = UNSET
        if not isinstance(self.provider_reputation, Unset):
            provider_reputation = self.provider_reputation.to_dict()

        rejection_reason = self.rejection_reason

        requester_id = self.requester_id

        requester_name = self.requester_name

        requester_reputation: dict[str, Any] | Unset = UNSET
        if not isinstance(self.requester_reputation, Unset):
            requester_reputation = self.requester_reputation.to_dict()

        requires_proof = self.requires_proof

        reward_amount = self.reward_amount

        reward_description = self.reward_description

        reward_type: str | Unset = UNSET
        if not isinstance(self.reward_type, Unset):
            reward_type = self.reward_type.value

        route_hint = self.route_hint

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        terms_version = self.terms_version

        title = self.title

        updated_at: str | Unset = UNSET
        if not isinstance(self.updated_at, Unset):
            updated_at = self.updated_at.isoformat()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if accepted_at is not UNSET:
            field_dict["acceptedAt"] = accepted_at
        if campus is not UNSET:
            field_dict["campus"] = campus
        if cancellation_reason is not UNSET:
            field_dict["cancellationReason"] = cancellation_reason
        if cancelled_at is not UNSET:
            field_dict["cancelledAt"] = cancelled_at
        if candidate_count is not UNSET:
            field_dict["candidateCount"] = candidate_count
        if category is not UNSET:
            field_dict["category"] = category
        if completed_at is not UNSET:
            field_dict["completedAt"] = completed_at
        if completion_standard is not UNSET:
            field_dict["completionStandard"] = completion_standard
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if deadline is not UNSET:
            field_dict["deadline"] = deadline
        if delivery_deadline is not UNSET:
            field_dict["deliveryDeadline"] = delivery_deadline
        if delivery_location is not UNSET:
            field_dict["deliveryLocation"] = delivery_location
        if description is not UNSET:
            field_dict["description"] = description
        if id is not UNSET:
            field_dict["id"] = id
        if location is not UNSET:
            field_dict["location"] = location
        if matching_mode is not UNSET:
            field_dict["matchingMode"] = matching_mode
        if provider_id is not UNSET:
            field_dict["providerId"] = provider_id
        if provider_name is not UNSET:
            field_dict["providerName"] = provider_name
        if provider_reputation is not UNSET:
            field_dict["providerReputation"] = provider_reputation
        if rejection_reason is not UNSET:
            field_dict["rejectionReason"] = rejection_reason
        if requester_id is not UNSET:
            field_dict["requesterId"] = requester_id
        if requester_name is not UNSET:
            field_dict["requesterName"] = requester_name
        if requester_reputation is not UNSET:
            field_dict["requesterReputation"] = requester_reputation
        if requires_proof is not UNSET:
            field_dict["requiresProof"] = requires_proof
        if reward_amount is not UNSET:
            field_dict["rewardAmount"] = reward_amount
        if reward_description is not UNSET:
            field_dict["rewardDescription"] = reward_description
        if reward_type is not UNSET:
            field_dict["rewardType"] = reward_type
        if route_hint is not UNSET:
            field_dict["routeHint"] = route_hint
        if status is not UNSET:
            field_dict["status"] = status
        if terms_version is not UNSET:
            field_dict["termsVersion"] = terms_version
        if title is not UNSET:
            field_dict["title"] = title
        if updated_at is not UNSET:
            field_dict["updatedAt"] = updated_at

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.task_reputation import TaskReputation

        d = dict(src_dict)
        _accepted_at = d.pop("acceptedAt", UNSET)
        accepted_at: datetime.datetime | Unset
        if isinstance(_accepted_at, Unset):
            accepted_at = UNSET
        else:
            accepted_at = datetime.datetime.fromisoformat(_accepted_at)

        _campus = d.pop("campus", UNSET)
        campus: TaskListItemViewCampus | Unset
        if isinstance(_campus, Unset):
            campus = UNSET
        else:
            campus = TaskListItemViewCampus(_campus)

        _cancellation_reason = d.pop("cancellationReason", UNSET)
        cancellation_reason: TaskListItemViewCancellationReason | Unset
        if isinstance(_cancellation_reason, Unset):
            cancellation_reason = UNSET
        else:
            cancellation_reason = TaskListItemViewCancellationReason(
                _cancellation_reason
            )

        _cancelled_at = d.pop("cancelledAt", UNSET)
        cancelled_at: datetime.datetime | Unset
        if isinstance(_cancelled_at, Unset):
            cancelled_at = UNSET
        else:
            cancelled_at = datetime.datetime.fromisoformat(_cancelled_at)

        candidate_count = d.pop("candidateCount", UNSET)

        _category = d.pop("category", UNSET)
        category: TaskListItemViewCategory | Unset
        if isinstance(_category, Unset):
            category = UNSET
        else:
            category = TaskListItemViewCategory(_category)

        _completed_at = d.pop("completedAt", UNSET)
        completed_at: datetime.datetime | Unset
        if isinstance(_completed_at, Unset):
            completed_at = UNSET
        else:
            completed_at = datetime.datetime.fromisoformat(_completed_at)

        completion_standard = d.pop("completionStandard", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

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

        delivery_location = d.pop("deliveryLocation", UNSET)

        description = d.pop("description", UNSET)

        id = d.pop("id", UNSET)

        location = d.pop("location", UNSET)

        _matching_mode = d.pop("matchingMode", UNSET)
        matching_mode: TaskListItemViewMatchingMode | Unset
        if isinstance(_matching_mode, Unset):
            matching_mode = UNSET
        else:
            matching_mode = TaskListItemViewMatchingMode(_matching_mode)

        provider_id = d.pop("providerId", UNSET)

        provider_name = d.pop("providerName", UNSET)

        _provider_reputation = d.pop("providerReputation", UNSET)
        provider_reputation: TaskReputation | Unset
        if isinstance(_provider_reputation, Unset):
            provider_reputation = UNSET
        else:
            provider_reputation = TaskReputation.from_dict(_provider_reputation)

        rejection_reason = d.pop("rejectionReason", UNSET)

        requester_id = d.pop("requesterId", UNSET)

        requester_name = d.pop("requesterName", UNSET)

        _requester_reputation = d.pop("requesterReputation", UNSET)
        requester_reputation: TaskReputation | Unset
        if isinstance(_requester_reputation, Unset):
            requester_reputation = UNSET
        else:
            requester_reputation = TaskReputation.from_dict(_requester_reputation)

        requires_proof = d.pop("requiresProof", UNSET)

        reward_amount = d.pop("rewardAmount", UNSET)

        reward_description = d.pop("rewardDescription", UNSET)

        _reward_type = d.pop("rewardType", UNSET)
        reward_type: TaskListItemViewRewardType | Unset
        if isinstance(_reward_type, Unset):
            reward_type = UNSET
        else:
            reward_type = TaskListItemViewRewardType(_reward_type)

        route_hint = d.pop("routeHint", UNSET)

        _status = d.pop("status", UNSET)
        status: TaskListItemViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = TaskListItemViewStatus(_status)

        terms_version = d.pop("termsVersion", UNSET)

        title = d.pop("title", UNSET)

        _updated_at = d.pop("updatedAt", UNSET)
        updated_at: datetime.datetime | Unset
        if isinstance(_updated_at, Unset):
            updated_at = UNSET
        else:
            updated_at = datetime.datetime.fromisoformat(_updated_at)

        task_list_item_view = cls(
            accepted_at=accepted_at,
            campus=campus,
            cancellation_reason=cancellation_reason,
            cancelled_at=cancelled_at,
            candidate_count=candidate_count,
            category=category,
            completed_at=completed_at,
            completion_standard=completion_standard,
            created_at=created_at,
            deadline=deadline,
            delivery_deadline=delivery_deadline,
            delivery_location=delivery_location,
            description=description,
            id=id,
            location=location,
            matching_mode=matching_mode,
            provider_id=provider_id,
            provider_name=provider_name,
            provider_reputation=provider_reputation,
            rejection_reason=rejection_reason,
            requester_id=requester_id,
            requester_name=requester_name,
            requester_reputation=requester_reputation,
            requires_proof=requires_proof,
            reward_amount=reward_amount,
            reward_description=reward_description,
            reward_type=reward_type,
            route_hint=route_hint,
            status=status,
            terms_version=terms_version,
            title=title,
            updated_at=updated_at,
        )

        task_list_item_view.additional_properties = d
        return task_list_item_view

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
