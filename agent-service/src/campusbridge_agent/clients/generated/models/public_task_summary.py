from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.public_task_summary_category import PublicTaskSummaryCategory
from ..models.public_task_summary_reward_type import PublicTaskSummaryRewardType
from ..models.public_task_summary_status import PublicTaskSummaryStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="PublicTaskSummary")


@_attrs_define
class PublicTaskSummary:
    """公开主页上的任务摘要

    Attributes:
        campus (str | Unset):
        category (PublicTaskSummaryCategory | Unset): 任务品类
        deadline (datetime.datetime | Unset):
        id (int | Unset):
        location (str | Unset):
        reward_amount (int | Unset): 线上支付报酬金额（元）
        reward_description (str | Unset):
        reward_type (PublicTaskSummaryRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        status (PublicTaskSummaryStatus | Unset): 任务发布与招募状态
        title (str | Unset):
    """

    campus: str | Unset = UNSET
    category: PublicTaskSummaryCategory | Unset = UNSET
    deadline: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    location: str | Unset = UNSET
    reward_amount: int | Unset = UNSET
    reward_description: str | Unset = UNSET
    reward_type: PublicTaskSummaryRewardType | Unset = UNSET
    status: PublicTaskSummaryStatus | Unset = UNSET
    title: str | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        campus = self.campus

        category: str | Unset = UNSET
        if not isinstance(self.category, Unset):
            category = self.category.value

        deadline: str | Unset = UNSET
        if not isinstance(self.deadline, Unset):
            deadline = self.deadline.isoformat()

        id = self.id

        location = self.location

        reward_amount = self.reward_amount

        reward_description = self.reward_description

        reward_type: str | Unset = UNSET
        if not isinstance(self.reward_type, Unset):
            reward_type = self.reward_type.value

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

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
        if id is not UNSET:
            field_dict["id"] = id
        if location is not UNSET:
            field_dict["location"] = location
        if reward_amount is not UNSET:
            field_dict["rewardAmount"] = reward_amount
        if reward_description is not UNSET:
            field_dict["rewardDescription"] = reward_description
        if reward_type is not UNSET:
            field_dict["rewardType"] = reward_type
        if status is not UNSET:
            field_dict["status"] = status
        if title is not UNSET:
            field_dict["title"] = title

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        campus = d.pop("campus", UNSET)

        _category = d.pop("category", UNSET)
        category: PublicTaskSummaryCategory | Unset
        if isinstance(_category, Unset):
            category = UNSET
        else:
            category = PublicTaskSummaryCategory(_category)

        _deadline = d.pop("deadline", UNSET)
        deadline: datetime.datetime | Unset
        if isinstance(_deadline, Unset):
            deadline = UNSET
        else:
            deadline = datetime.datetime.fromisoformat(_deadline)

        id = d.pop("id", UNSET)

        location = d.pop("location", UNSET)

        reward_amount = d.pop("rewardAmount", UNSET)

        reward_description = d.pop("rewardDescription", UNSET)

        _reward_type = d.pop("rewardType", UNSET)
        reward_type: PublicTaskSummaryRewardType | Unset
        if isinstance(_reward_type, Unset):
            reward_type = UNSET
        else:
            reward_type = PublicTaskSummaryRewardType(_reward_type)

        _status = d.pop("status", UNSET)
        status: PublicTaskSummaryStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = PublicTaskSummaryStatus(_status)

        title = d.pop("title", UNSET)

        public_task_summary = cls(
            campus=campus,
            category=category,
            deadline=deadline,
            id=id,
            location=location,
            reward_amount=reward_amount,
            reward_description=reward_description,
            reward_type=reward_type,
            status=status,
            title=title,
        )

        public_task_summary.additional_properties = d
        return public_task_summary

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
