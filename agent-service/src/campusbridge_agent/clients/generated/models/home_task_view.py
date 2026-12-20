from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.home_task_view_campus import HomeTaskViewCampus
from ..models.home_task_view_category import HomeTaskViewCategory
from ..models.home_task_view_matching_mode import HomeTaskViewMatchingMode
from ..models.home_task_view_reward_type import HomeTaskViewRewardType
from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.task_reputation import TaskReputation


T = TypeVar("T", bound="HomeTaskView")


@_attrs_define
class HomeTaskView:
    """
    Attributes:
        campus (HomeTaskViewCampus | Unset):
        category (HomeTaskViewCategory | Unset): 任务品类
        deadline (datetime.datetime | Unset):
        delivery_deadline (datetime.datetime | Unset):
        delivery_location (str | Unset):
        description (str | Unset):
        id (int | Unset):
        location (str | Unset):
        matching_mode (HomeTaskViewMatchingMode | Unset): 接单模式
        requester_id (int | Unset):
        requester_reputation (TaskReputation | Unset):
        reward_amount (int | Unset):
        reward_description (str | Unset):
        reward_type (HomeTaskViewRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        title (str | Unset):
    """

    campus: HomeTaskViewCampus | Unset = UNSET
    category: HomeTaskViewCategory | Unset = UNSET
    deadline: datetime.datetime | Unset = UNSET
    delivery_deadline: datetime.datetime | Unset = UNSET
    delivery_location: str | Unset = UNSET
    description: str | Unset = UNSET
    id: int | Unset = UNSET
    location: str | Unset = UNSET
    matching_mode: HomeTaskViewMatchingMode | Unset = UNSET
    requester_id: int | Unset = UNSET
    requester_reputation: TaskReputation | Unset = UNSET
    reward_amount: int | Unset = UNSET
    reward_description: str | Unset = UNSET
    reward_type: HomeTaskViewRewardType | Unset = UNSET
    title: str | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        campus: str | Unset = UNSET
        if not isinstance(self.campus, Unset):
            campus = self.campus.value

        category: str | Unset = UNSET
        if not isinstance(self.category, Unset):
            category = self.category.value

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

        requester_id = self.requester_id

        requester_reputation: dict[str, Any] | Unset = UNSET
        if not isinstance(self.requester_reputation, Unset):
            requester_reputation = self.requester_reputation.to_dict()

        reward_amount = self.reward_amount

        reward_description = self.reward_description

        reward_type: str | Unset = UNSET
        if not isinstance(self.reward_type, Unset):
            reward_type = self.reward_type.value

        title = self.title

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if campus is not UNSET:
            field_dict["campus"] = campus
        if category is not UNSET:
            field_dict["category"] = category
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
        if requester_id is not UNSET:
            field_dict["requesterId"] = requester_id
        if requester_reputation is not UNSET:
            field_dict["requesterReputation"] = requester_reputation
        if reward_amount is not UNSET:
            field_dict["rewardAmount"] = reward_amount
        if reward_description is not UNSET:
            field_dict["rewardDescription"] = reward_description
        if reward_type is not UNSET:
            field_dict["rewardType"] = reward_type
        if title is not UNSET:
            field_dict["title"] = title

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.task_reputation import TaskReputation

        d = dict(src_dict)
        _campus = d.pop("campus", UNSET)
        campus: HomeTaskViewCampus | Unset
        if isinstance(_campus, Unset):
            campus = UNSET
        else:
            campus = HomeTaskViewCampus(_campus)

        _category = d.pop("category", UNSET)
        category: HomeTaskViewCategory | Unset
        if isinstance(_category, Unset):
            category = UNSET
        else:
            category = HomeTaskViewCategory(_category)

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
        matching_mode: HomeTaskViewMatchingMode | Unset
        if isinstance(_matching_mode, Unset):
            matching_mode = UNSET
        else:
            matching_mode = HomeTaskViewMatchingMode(_matching_mode)

        requester_id = d.pop("requesterId", UNSET)

        _requester_reputation = d.pop("requesterReputation", UNSET)
        requester_reputation: TaskReputation | Unset
        if isinstance(_requester_reputation, Unset):
            requester_reputation = UNSET
        else:
            requester_reputation = TaskReputation.from_dict(_requester_reputation)

        reward_amount = d.pop("rewardAmount", UNSET)

        reward_description = d.pop("rewardDescription", UNSET)

        _reward_type = d.pop("rewardType", UNSET)
        reward_type: HomeTaskViewRewardType | Unset
        if isinstance(_reward_type, Unset):
            reward_type = UNSET
        else:
            reward_type = HomeTaskViewRewardType(_reward_type)

        title = d.pop("title", UNSET)

        home_task_view = cls(
            campus=campus,
            category=category,
            deadline=deadline,
            delivery_deadline=delivery_deadline,
            delivery_location=delivery_location,
            description=description,
            id=id,
            location=location,
            matching_mode=matching_mode,
            requester_id=requester_id,
            requester_reputation=requester_reputation,
            reward_amount=reward_amount,
            reward_description=reward_description,
            reward_type=reward_type,
            title=title,
        )

        home_task_view.additional_properties = d
        return home_task_view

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
