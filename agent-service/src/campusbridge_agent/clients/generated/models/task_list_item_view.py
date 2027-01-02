from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.cancellation_reason import CancellationReason
from ..models.task_list_item_view_campus import TaskListItemViewCampus
from ..models.task_list_item_view_category import TaskListItemViewCategory
from ..models.task_list_item_view_matching_mode import TaskListItemViewMatchingMode
from ..models.task_list_item_view_reward_type import TaskListItemViewRewardType
from ..models.task_list_item_view_status import TaskListItemViewStatus

if TYPE_CHECKING:
    from ..models.task_reputation import TaskReputation


T = TypeVar("T", bound="TaskListItemView")


@_attrs_define
class TaskListItemView:
    """任务摘要和双方合作统计

    Attributes:
        accepted_at (datetime.datetime | None):
        campus (TaskListItemViewCampus):
        cancellation_reason (CancellationReason | None):
        cancelled_at (datetime.datetime | None):
        candidate_count (int | None):
        category (TaskListItemViewCategory): 任务品类
        completed_at (datetime.datetime | None):
        completion_standard (str):
        created_at (datetime.datetime):
        deadline (datetime.datetime):
        delivery_deadline (datetime.datetime):
        delivery_location (None | str):
        description (str):
        id (UUID):
        location (str):
        matching_mode (TaskListItemViewMatchingMode): 接单模式
        provider_id (None | UUID):
        provider_name (None | str):
        provider_reputation (None | TaskReputation):
        rejection_reason (None | str):
        requester_id (UUID):
        requester_name (None | str):
        requester_reputation (TaskReputation):
        requires_proof (bool):
        reward_amount (int | None): 线上支付报酬金额（元）
        reward_description (None | str):
        reward_type (TaskListItemViewRewardType): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        route_hint (None | str):
        status (TaskListItemViewStatus): 任务状态
        terms_version (int):
        title (str):
        updated_at (datetime.datetime):
    """

    accepted_at: datetime.datetime | None
    campus: TaskListItemViewCampus
    cancellation_reason: CancellationReason | None
    cancelled_at: datetime.datetime | None
    candidate_count: int | None
    category: TaskListItemViewCategory
    completed_at: datetime.datetime | None
    completion_standard: str
    created_at: datetime.datetime
    deadline: datetime.datetime
    delivery_deadline: datetime.datetime
    delivery_location: None | str
    description: str
    id: UUID
    location: str
    matching_mode: TaskListItemViewMatchingMode
    provider_id: None | UUID
    provider_name: None | str
    provider_reputation: None | TaskReputation
    rejection_reason: None | str
    requester_id: UUID
    requester_name: None | str
    requester_reputation: TaskReputation
    requires_proof: bool
    reward_amount: int | None
    reward_description: None | str
    reward_type: TaskListItemViewRewardType
    route_hint: None | str
    status: TaskListItemViewStatus
    terms_version: int
    title: str
    updated_at: datetime.datetime
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        from ..models.task_reputation import TaskReputation

        accepted_at: None | str
        if isinstance(self.accepted_at, datetime.datetime):
            accepted_at = self.accepted_at.isoformat()
        else:
            accepted_at = self.accepted_at

        campus = self.campus.value

        cancellation_reason: None | str
        if isinstance(self.cancellation_reason, CancellationReason):
            cancellation_reason = self.cancellation_reason.value
        else:
            cancellation_reason = self.cancellation_reason

        cancelled_at: None | str
        if isinstance(self.cancelled_at, datetime.datetime):
            cancelled_at = self.cancelled_at.isoformat()
        else:
            cancelled_at = self.cancelled_at

        candidate_count: int | None
        candidate_count = self.candidate_count

        category = self.category.value

        completed_at: None | str
        if isinstance(self.completed_at, datetime.datetime):
            completed_at = self.completed_at.isoformat()
        else:
            completed_at = self.completed_at

        completion_standard = self.completion_standard

        created_at = self.created_at.isoformat()

        deadline = self.deadline.isoformat()

        delivery_deadline = self.delivery_deadline.isoformat()

        delivery_location: None | str
        delivery_location = self.delivery_location

        description = self.description

        id = str(self.id)

        location = self.location

        matching_mode = self.matching_mode.value

        provider_id: None | str
        if isinstance(self.provider_id, UUID):
            provider_id = str(self.provider_id)
        else:
            provider_id = self.provider_id

        provider_name: None | str
        provider_name = self.provider_name

        provider_reputation: dict[str, Any] | None
        if isinstance(self.provider_reputation, TaskReputation):
            provider_reputation = self.provider_reputation.to_dict()
        else:
            provider_reputation = self.provider_reputation

        rejection_reason: None | str
        rejection_reason = self.rejection_reason

        requester_id = str(self.requester_id)

        requester_name: None | str
        requester_name = self.requester_name

        requester_reputation = self.requester_reputation.to_dict()

        requires_proof = self.requires_proof

        reward_amount: int | None
        reward_amount = self.reward_amount

        reward_description: None | str
        reward_description = self.reward_description

        reward_type = self.reward_type.value

        route_hint: None | str
        route_hint = self.route_hint

        status = self.status.value

        terms_version = self.terms_version

        title = self.title

        updated_at = self.updated_at.isoformat()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "acceptedAt": accepted_at,
                "campus": campus,
                "cancellationReason": cancellation_reason,
                "cancelledAt": cancelled_at,
                "candidateCount": candidate_count,
                "category": category,
                "completedAt": completed_at,
                "completionStandard": completion_standard,
                "createdAt": created_at,
                "deadline": deadline,
                "deliveryDeadline": delivery_deadline,
                "deliveryLocation": delivery_location,
                "description": description,
                "id": id,
                "location": location,
                "matchingMode": matching_mode,
                "providerId": provider_id,
                "providerName": provider_name,
                "providerReputation": provider_reputation,
                "rejectionReason": rejection_reason,
                "requesterId": requester_id,
                "requesterName": requester_name,
                "requesterReputation": requester_reputation,
                "requiresProof": requires_proof,
                "rewardAmount": reward_amount,
                "rewardDescription": reward_description,
                "rewardType": reward_type,
                "routeHint": route_hint,
                "status": status,
                "termsVersion": terms_version,
                "title": title,
                "updatedAt": updated_at,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.task_reputation import TaskReputation

        d = dict(src_dict)

        def _parse_accepted_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                accepted_at_type_0 = datetime.datetime.fromisoformat(data)

                return accepted_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        accepted_at = _parse_accepted_at(d.pop("acceptedAt"))

        campus = TaskListItemViewCampus(d.pop("campus"))

        def _parse_cancellation_reason(data: object) -> CancellationReason | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                cancellation_reason_type_0 = CancellationReason(data)

                return cancellation_reason_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(CancellationReason | None, data)

        cancellation_reason = _parse_cancellation_reason(d.pop("cancellationReason"))

        def _parse_cancelled_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                cancelled_at_type_0 = datetime.datetime.fromisoformat(data)

                return cancelled_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        cancelled_at = _parse_cancelled_at(d.pop("cancelledAt"))

        def _parse_candidate_count(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        candidate_count = _parse_candidate_count(d.pop("candidateCount"))

        category = TaskListItemViewCategory(d.pop("category"))

        def _parse_completed_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                completed_at_type_0 = datetime.datetime.fromisoformat(data)

                return completed_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        completed_at = _parse_completed_at(d.pop("completedAt"))

        completion_standard = d.pop("completionStandard")

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        deadline = datetime.datetime.fromisoformat(d.pop("deadline"))

        delivery_deadline = datetime.datetime.fromisoformat(d.pop("deliveryDeadline"))

        def _parse_delivery_location(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        delivery_location = _parse_delivery_location(d.pop("deliveryLocation"))

        description = d.pop("description")

        id = UUID(d.pop("id"))

        location = d.pop("location")

        matching_mode = TaskListItemViewMatchingMode(d.pop("matchingMode"))

        def _parse_provider_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                provider_id_type_0 = UUID(data)

                return provider_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        provider_id = _parse_provider_id(d.pop("providerId"))

        def _parse_provider_name(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        provider_name = _parse_provider_name(d.pop("providerName"))

        def _parse_provider_reputation(data: object) -> None | TaskReputation:
            if data is None:
                return data
            try:
                if not isinstance(data, dict):
                    raise TypeError()
                provider_reputation_type_0 = TaskReputation.from_dict(data)

                return provider_reputation_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | TaskReputation, data)

        provider_reputation = _parse_provider_reputation(d.pop("providerReputation"))

        def _parse_rejection_reason(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        rejection_reason = _parse_rejection_reason(d.pop("rejectionReason"))

        requester_id = UUID(d.pop("requesterId"))

        def _parse_requester_name(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        requester_name = _parse_requester_name(d.pop("requesterName"))

        requester_reputation = TaskReputation.from_dict(d.pop("requesterReputation"))

        requires_proof = d.pop("requiresProof")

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

        reward_type = TaskListItemViewRewardType(d.pop("rewardType"))

        def _parse_route_hint(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        route_hint = _parse_route_hint(d.pop("routeHint"))

        status = TaskListItemViewStatus(d.pop("status"))

        terms_version = d.pop("termsVersion")

        title = d.pop("title")

        updated_at = datetime.datetime.fromisoformat(d.pop("updatedAt"))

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
