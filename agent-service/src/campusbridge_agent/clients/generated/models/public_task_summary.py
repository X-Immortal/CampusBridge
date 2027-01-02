from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.public_task_summary_campus import PublicTaskSummaryCampus
from ..models.public_task_summary_category import PublicTaskSummaryCategory
from ..models.public_task_summary_matching_mode import PublicTaskSummaryMatchingMode
from ..models.public_task_summary_reward_type import PublicTaskSummaryRewardType
from ..models.public_task_summary_status import PublicTaskSummaryStatus

T = TypeVar("T", bound="PublicTaskSummary")


@_attrs_define
class PublicTaskSummary:
    """公开主页上的任务摘要

    Attributes:
        campus (PublicTaskSummaryCampus):
        category (PublicTaskSummaryCategory): 任务品类
        created_at (datetime.datetime):
        deadline (datetime.datetime):
        delivery_deadline (datetime.datetime):
        delivery_location (None | str):
        id (UUID):
        location (str):
        matching_mode (PublicTaskSummaryMatchingMode): 接单模式
        reward_amount (int | None): 线上支付报酬金额（元）
        reward_description (None | str):
        reward_type (PublicTaskSummaryRewardType): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        status (PublicTaskSummaryStatus): 任务状态
        summary (str): 任务描述前 120 个字符，超出时追加 ...
        title (str):
    """

    campus: PublicTaskSummaryCampus
    category: PublicTaskSummaryCategory
    created_at: datetime.datetime
    deadline: datetime.datetime
    delivery_deadline: datetime.datetime
    delivery_location: None | str
    id: UUID
    location: str
    matching_mode: PublicTaskSummaryMatchingMode
    reward_amount: int | None
    reward_description: None | str
    reward_type: PublicTaskSummaryRewardType
    status: PublicTaskSummaryStatus
    summary: str
    title: str
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        campus = self.campus.value

        category = self.category.value

        created_at = self.created_at.isoformat()

        deadline = self.deadline.isoformat()

        delivery_deadline = self.delivery_deadline.isoformat()

        delivery_location: None | str
        delivery_location = self.delivery_location

        id = str(self.id)

        location = self.location

        matching_mode = self.matching_mode.value

        reward_amount: int | None
        reward_amount = self.reward_amount

        reward_description: None | str
        reward_description = self.reward_description

        reward_type = self.reward_type.value

        status = self.status.value

        summary = self.summary

        title = self.title

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "campus": campus,
                "category": category,
                "createdAt": created_at,
                "deadline": deadline,
                "deliveryDeadline": delivery_deadline,
                "deliveryLocation": delivery_location,
                "id": id,
                "location": location,
                "matchingMode": matching_mode,
                "rewardAmount": reward_amount,
                "rewardDescription": reward_description,
                "rewardType": reward_type,
                "status": status,
                "summary": summary,
                "title": title,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        campus = PublicTaskSummaryCampus(d.pop("campus"))

        category = PublicTaskSummaryCategory(d.pop("category"))

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        deadline = datetime.datetime.fromisoformat(d.pop("deadline"))

        delivery_deadline = datetime.datetime.fromisoformat(d.pop("deliveryDeadline"))

        def _parse_delivery_location(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        delivery_location = _parse_delivery_location(d.pop("deliveryLocation"))

        id = UUID(d.pop("id"))

        location = d.pop("location")

        matching_mode = PublicTaskSummaryMatchingMode(d.pop("matchingMode"))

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

        reward_type = PublicTaskSummaryRewardType(d.pop("rewardType"))

        status = PublicTaskSummaryStatus(d.pop("status"))

        summary = d.pop("summary")

        title = d.pop("title")

        public_task_summary = cls(
            campus=campus,
            category=category,
            created_at=created_at,
            deadline=deadline,
            delivery_deadline=delivery_deadline,
            delivery_location=delivery_location,
            id=id,
            location=location,
            matching_mode=matching_mode,
            reward_amount=reward_amount,
            reward_description=reward_description,
            reward_type=reward_type,
            status=status,
            summary=summary,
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
