from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.task_list_item_view_category import TaskListItemViewCategory
from ..models.task_list_item_view_matching_mode import TaskListItemViewMatchingMode
from ..models.task_list_item_view_reward_type import TaskListItemViewRewardType
from ..models.task_list_item_view_status import TaskListItemViewStatus
from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.public_reputation import PublicReputation


T = TypeVar("T", bound="TaskListItemView")


@_attrs_define
class TaskListItemView:
    """任务摘要、当前履约及参与者画像

    Attributes:
        campus (str | Unset):
        category (TaskListItemViewCategory | Unset): 任务品类
        completion_standard (str | Unset):
        created_at (datetime.datetime | Unset):
        current_fulfillment_id (int | Unset):
        deadline (datetime.datetime | Unset):
        delivery_location (str | Unset):
        description (str | Unset):
        id (int | Unset):
        location (str | Unset):
        matching_mode (TaskListItemViewMatchingMode | Unset): 接单模式
        provider_id (int | Unset):
        provider_name (str | Unset):
        provider_reputation (PublicReputation | Unset):
        requester_id (int | Unset):
        requester_name (str | Unset):
        requester_reputation (PublicReputation | Unset):
        requires_proof (bool | Unset):
        reward_amount (int | Unset): 线上支付报酬金额（元）
        reward_description (str | Unset):
        reward_type (TaskListItemViewRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        route_hint (str | Unset):
        status (TaskListItemViewStatus | Unset): 任务发布与招募状态
        title (str | Unset):
        updated_at (datetime.datetime | Unset):
    """

    campus: str | Unset = UNSET
    category: TaskListItemViewCategory | Unset = UNSET
    completion_standard: str | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    current_fulfillment_id: int | Unset = UNSET
    deadline: datetime.datetime | Unset = UNSET
    delivery_location: str | Unset = UNSET
    description: str | Unset = UNSET
    id: int | Unset = UNSET
    location: str | Unset = UNSET
    matching_mode: TaskListItemViewMatchingMode | Unset = UNSET
    provider_id: int | Unset = UNSET
    provider_name: str | Unset = UNSET
    provider_reputation: PublicReputation | Unset = UNSET
    requester_id: int | Unset = UNSET
    requester_name: str | Unset = UNSET
    requester_reputation: PublicReputation | Unset = UNSET
    requires_proof: bool | Unset = UNSET
    reward_amount: int | Unset = UNSET
    reward_description: str | Unset = UNSET
    reward_type: TaskListItemViewRewardType | Unset = UNSET
    route_hint: str | Unset = UNSET
    status: TaskListItemViewStatus | Unset = UNSET
    title: str | Unset = UNSET
    updated_at: datetime.datetime | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        campus = self.campus

        category: str | Unset = UNSET
        if not isinstance(self.category, Unset):
            category = self.category.value

        completion_standard = self.completion_standard

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        current_fulfillment_id = self.current_fulfillment_id

        deadline: str | Unset = UNSET
        if not isinstance(self.deadline, Unset):
            deadline = self.deadline.isoformat()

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

        title = self.title

        updated_at: str | Unset = UNSET
        if not isinstance(self.updated_at, Unset):
            updated_at = self.updated_at.isoformat()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if campus is not UNSET:
            field_dict["campus"] = campus
        if category is not UNSET:
            field_dict["category"] = category
        if completion_standard is not UNSET:
            field_dict["completionStandard"] = completion_standard
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if current_fulfillment_id is not UNSET:
            field_dict["currentFulfillmentId"] = current_fulfillment_id
        if deadline is not UNSET:
            field_dict["deadline"] = deadline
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
        if title is not UNSET:
            field_dict["title"] = title
        if updated_at is not UNSET:
            field_dict["updatedAt"] = updated_at

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.public_reputation import PublicReputation

        d = dict(src_dict)
        campus = d.pop("campus", UNSET)

        _category = d.pop("category", UNSET)
        category: TaskListItemViewCategory | Unset
        if isinstance(_category, Unset):
            category = UNSET
        else:
            category = TaskListItemViewCategory(_category)

        completion_standard = d.pop("completionStandard", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        current_fulfillment_id = d.pop("currentFulfillmentId", UNSET)

        _deadline = d.pop("deadline", UNSET)
        deadline: datetime.datetime | Unset
        if isinstance(_deadline, Unset):
            deadline = UNSET
        else:
            deadline = datetime.datetime.fromisoformat(_deadline)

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
        provider_reputation: PublicReputation | Unset
        if isinstance(_provider_reputation, Unset):
            provider_reputation = UNSET
        else:
            provider_reputation = PublicReputation.from_dict(_provider_reputation)

        requester_id = d.pop("requesterId", UNSET)

        requester_name = d.pop("requesterName", UNSET)

        _requester_reputation = d.pop("requesterReputation", UNSET)
        requester_reputation: PublicReputation | Unset
        if isinstance(_requester_reputation, Unset):
            requester_reputation = UNSET
        else:
            requester_reputation = PublicReputation.from_dict(_requester_reputation)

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

        title = d.pop("title", UNSET)

        _updated_at = d.pop("updatedAt", UNSET)
        updated_at: datetime.datetime | Unset
        if isinstance(_updated_at, Unset):
            updated_at = UNSET
        else:
            updated_at = datetime.datetime.fromisoformat(_updated_at)

        task_list_item_view = cls(
            campus=campus,
            category=category,
            completion_standard=completion_standard,
            created_at=created_at,
            current_fulfillment_id=current_fulfillment_id,
            deadline=deadline,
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
            route_hint=route_hint,
            status=status,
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
