from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.home_task_view_campus import HomeTaskViewCampus
from ..models.home_task_view_category import HomeTaskViewCategory
from ..models.home_task_view_matching_mode import HomeTaskViewMatchingMode
from ..models.home_task_view_reward_type import HomeTaskViewRewardType

if TYPE_CHECKING:
    from ..models.task_reputation import TaskReputation


T = TypeVar("T", bound="HomeTaskView")


@_attrs_define
class HomeTaskView:
    """
    Attributes:
        campus (HomeTaskViewCampus):
        category (HomeTaskViewCategory): 任务品类
        deadline (datetime.datetime):
        delivery_deadline (datetime.datetime):
        delivery_location (None | str):
        description (str):
        id (UUID):
        location (str):
        matching_mode (HomeTaskViewMatchingMode): 接单模式
        requester_id (UUID):
        requester_reputation (TaskReputation):
        reward_amount (int | None):
        reward_description (None | str):
        reward_type (HomeTaskViewRewardType): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        title (str):
    """

    campus: HomeTaskViewCampus
    category: HomeTaskViewCategory
    deadline: datetime.datetime
    delivery_deadline: datetime.datetime
    delivery_location: None | str
    description: str
    id: UUID
    location: str
    matching_mode: HomeTaskViewMatchingMode
    requester_id: UUID
    requester_reputation: TaskReputation
    reward_amount: int | None
    reward_description: None | str
    reward_type: HomeTaskViewRewardType
    title: str
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        campus = self.campus.value

        category = self.category.value

        deadline = self.deadline.isoformat()

        delivery_deadline = self.delivery_deadline.isoformat()

        delivery_location: None | str
        delivery_location = self.delivery_location

        description = self.description

        id = str(self.id)

        location = self.location

        matching_mode = self.matching_mode.value

        requester_id = str(self.requester_id)

        requester_reputation = self.requester_reputation.to_dict()

        reward_amount: int | None
        reward_amount = self.reward_amount

        reward_description: None | str
        reward_description = self.reward_description

        reward_type = self.reward_type.value

        title = self.title

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "campus": campus,
                "category": category,
                "deadline": deadline,
                "deliveryDeadline": delivery_deadline,
                "deliveryLocation": delivery_location,
                "description": description,
                "id": id,
                "location": location,
                "matchingMode": matching_mode,
                "requesterId": requester_id,
                "requesterReputation": requester_reputation,
                "rewardAmount": reward_amount,
                "rewardDescription": reward_description,
                "rewardType": reward_type,
                "title": title,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.task_reputation import TaskReputation

        d = dict(src_dict)
        campus = HomeTaskViewCampus(d.pop("campus"))

        category = HomeTaskViewCategory(d.pop("category"))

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

        matching_mode = HomeTaskViewMatchingMode(d.pop("matchingMode"))

        requester_id = UUID(d.pop("requesterId"))

        requester_reputation = TaskReputation.from_dict(d.pop("requesterReputation"))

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

        reward_type = HomeTaskViewRewardType(d.pop("rewardType"))

        title = d.pop("title")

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
