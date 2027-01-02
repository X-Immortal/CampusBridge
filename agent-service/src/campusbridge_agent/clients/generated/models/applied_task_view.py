from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.applied_task_view_campus import AppliedTaskViewCampus
from ..models.applied_task_view_category import AppliedTaskViewCategory
from ..models.applied_task_view_matching_mode import AppliedTaskViewMatchingMode
from ..models.applied_task_view_reward_type import AppliedTaskViewRewardType
from ..models.applied_task_view_status import AppliedTaskViewStatus

if TYPE_CHECKING:
    from ..models.task_reputation import TaskReputation


T = TypeVar("T", bound="AppliedTaskView")


@_attrs_define
class AppliedTaskView:
    """
    Attributes:
        campus (AppliedTaskViewCampus):
        category (AppliedTaskViewCategory): 任务品类
        completion_standard (str):
        created_at (datetime.datetime):
        deadline (datetime.datetime):
        delivery_deadline (datetime.datetime):
        delivery_location (None | str):
        description (str):
        id (UUID):
        location (str):
        matching_mode (AppliedTaskViewMatchingMode): 接单模式
        provider_id (None | UUID):
        provider_name (None | str):
        provider_reputation (None | TaskReputation):
        requester_id (UUID):
        requester_name (None | str):
        requester_reputation (TaskReputation):
        requires_proof (bool):
        reward_amount (int | None):
        reward_description (None | str):
        reward_type (AppliedTaskViewRewardType): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        status (AppliedTaskViewStatus): 任务状态
        terms_version (int):
        title (str):
        updated_at (datetime.datetime):
    """

    campus: AppliedTaskViewCampus
    category: AppliedTaskViewCategory
    completion_standard: str
    created_at: datetime.datetime
    deadline: datetime.datetime
    delivery_deadline: datetime.datetime
    delivery_location: None | str
    description: str
    id: UUID
    location: str
    matching_mode: AppliedTaskViewMatchingMode
    provider_id: None | UUID
    provider_name: None | str
    provider_reputation: None | TaskReputation
    requester_id: UUID
    requester_name: None | str
    requester_reputation: TaskReputation
    requires_proof: bool
    reward_amount: int | None
    reward_description: None | str
    reward_type: AppliedTaskViewRewardType
    status: AppliedTaskViewStatus
    terms_version: int
    title: str
    updated_at: datetime.datetime
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        from ..models.task_reputation import TaskReputation

        campus = self.campus.value

        category = self.category.value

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

        status = self.status.value

        terms_version = self.terms_version

        title = self.title

        updated_at = self.updated_at.isoformat()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "campus": campus,
                "category": category,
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
                "requesterId": requester_id,
                "requesterName": requester_name,
                "requesterReputation": requester_reputation,
                "requiresProof": requires_proof,
                "rewardAmount": reward_amount,
                "rewardDescription": reward_description,
                "rewardType": reward_type,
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
        campus = AppliedTaskViewCampus(d.pop("campus"))

        category = AppliedTaskViewCategory(d.pop("category"))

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

        matching_mode = AppliedTaskViewMatchingMode(d.pop("matchingMode"))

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

        reward_type = AppliedTaskViewRewardType(d.pop("rewardType"))

        status = AppliedTaskViewStatus(d.pop("status"))

        terms_version = d.pop("termsVersion")

        title = d.pop("title")

        updated_at = datetime.datetime.fromisoformat(d.pop("updatedAt"))

        applied_task_view = cls(
            campus=campus,
            category=category,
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
            requester_id=requester_id,
            requester_name=requester_name,
            requester_reputation=requester_reputation,
            requires_proof=requires_proof,
            reward_amount=reward_amount,
            reward_description=reward_description,
            reward_type=reward_type,
            status=status,
            terms_version=terms_version,
            title=title,
            updated_at=updated_at,
        )

        applied_task_view.additional_properties = d
        return applied_task_view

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
