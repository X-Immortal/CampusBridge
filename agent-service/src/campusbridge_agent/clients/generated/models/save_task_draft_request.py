from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.save_task_draft_request_campus import SaveTaskDraftRequestCampus
from ..models.save_task_draft_request_category import SaveTaskDraftRequestCategory
from ..models.save_task_draft_request_matching_mode import (
    SaveTaskDraftRequestMatchingMode,
)
from ..models.save_task_draft_request_reward_type import SaveTaskDraftRequestRewardType
from ..types import UNSET, Unset

T = TypeVar("T", bound="SaveTaskDraftRequest")


@_attrs_define
class SaveTaskDraftRequest:
    """可分次填写的任务草稿

    Attributes:
        campus (SaveTaskDraftRequestCampus | Unset):
        category (SaveTaskDraftRequestCategory | Unset): 任务品类
        completion_standard (str | Unset):
        deadline (datetime.datetime | Unset):
        delivery_deadline (datetime.datetime | Unset):
        delivery_location (str | Unset):
        description (str | Unset):
        location (str | Unset):
        matching_mode (SaveTaskDraftRequestMatchingMode | Unset): 省略时沿用品类默认模式
        requires_proof (bool | Unset):
        reward_amount (int | None | Unset): 线上支付任务正式提交时须填正整数金额（元）
        reward_description (None | str | Unset): 线下报酬正式提交时须填写说明，其他类型可留空
        reward_type (SaveTaskDraftRequestRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        route_hint (str | Unset): 私密交付提示，可填写联系方式
        title (str | Unset):
    """

    campus: SaveTaskDraftRequestCampus | Unset = UNSET
    category: SaveTaskDraftRequestCategory | Unset = UNSET
    completion_standard: str | Unset = UNSET
    deadline: datetime.datetime | Unset = UNSET
    delivery_deadline: datetime.datetime | Unset = UNSET
    delivery_location: str | Unset = UNSET
    description: str | Unset = UNSET
    location: str | Unset = UNSET
    matching_mode: SaveTaskDraftRequestMatchingMode | Unset = UNSET
    requires_proof: bool | Unset = UNSET
    reward_amount: int | None | Unset = UNSET
    reward_description: None | str | Unset = UNSET
    reward_type: SaveTaskDraftRequestRewardType | Unset = UNSET
    route_hint: str | Unset = UNSET
    title: str | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        campus: str | Unset = UNSET
        if not isinstance(self.campus, Unset):
            campus = self.campus.value

        category: str | Unset = UNSET
        if not isinstance(self.category, Unset):
            category = self.category.value

        completion_standard = self.completion_standard

        deadline: str | Unset = UNSET
        if not isinstance(self.deadline, Unset):
            deadline = self.deadline.isoformat()

        delivery_deadline: str | Unset = UNSET
        if not isinstance(self.delivery_deadline, Unset):
            delivery_deadline = self.delivery_deadline.isoformat()

        delivery_location = self.delivery_location

        description = self.description

        location = self.location

        matching_mode: str | Unset = UNSET
        if not isinstance(self.matching_mode, Unset):
            matching_mode = self.matching_mode.value

        requires_proof = self.requires_proof

        reward_amount: int | None | Unset
        if isinstance(self.reward_amount, Unset):
            reward_amount = UNSET
        else:
            reward_amount = self.reward_amount

        reward_description: None | str | Unset
        if isinstance(self.reward_description, Unset):
            reward_description = UNSET
        else:
            reward_description = self.reward_description

        reward_type: str | Unset = UNSET
        if not isinstance(self.reward_type, Unset):
            reward_type = self.reward_type.value

        route_hint = self.route_hint

        title = self.title

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if campus is not UNSET:
            field_dict["campus"] = campus
        if category is not UNSET:
            field_dict["category"] = category
        if completion_standard is not UNSET:
            field_dict["completionStandard"] = completion_standard
        if deadline is not UNSET:
            field_dict["deadline"] = deadline
        if delivery_deadline is not UNSET:
            field_dict["deliveryDeadline"] = delivery_deadline
        if delivery_location is not UNSET:
            field_dict["deliveryLocation"] = delivery_location
        if description is not UNSET:
            field_dict["description"] = description
        if location is not UNSET:
            field_dict["location"] = location
        if matching_mode is not UNSET:
            field_dict["matchingMode"] = matching_mode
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
        if title is not UNSET:
            field_dict["title"] = title

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        _campus = d.pop("campus", UNSET)
        campus: SaveTaskDraftRequestCampus | Unset
        if isinstance(_campus, Unset):
            campus = UNSET
        else:
            campus = SaveTaskDraftRequestCampus(_campus)

        _category = d.pop("category", UNSET)
        category: SaveTaskDraftRequestCategory | Unset
        if isinstance(_category, Unset):
            category = UNSET
        else:
            category = SaveTaskDraftRequestCategory(_category)

        completion_standard = d.pop("completionStandard", UNSET)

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

        location = d.pop("location", UNSET)

        _matching_mode = d.pop("matchingMode", UNSET)
        matching_mode: SaveTaskDraftRequestMatchingMode | Unset
        if isinstance(_matching_mode, Unset):
            matching_mode = UNSET
        else:
            matching_mode = SaveTaskDraftRequestMatchingMode(_matching_mode)

        requires_proof = d.pop("requiresProof", UNSET)

        def _parse_reward_amount(data: object) -> int | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(int | None | Unset, data)

        reward_amount = _parse_reward_amount(d.pop("rewardAmount", UNSET))

        def _parse_reward_description(data: object) -> None | str | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(None | str | Unset, data)

        reward_description = _parse_reward_description(
            d.pop("rewardDescription", UNSET)
        )

        _reward_type = d.pop("rewardType", UNSET)
        reward_type: SaveTaskDraftRequestRewardType | Unset
        if isinstance(_reward_type, Unset):
            reward_type = UNSET
        else:
            reward_type = SaveTaskDraftRequestRewardType(_reward_type)

        route_hint = d.pop("routeHint", UNSET)

        title = d.pop("title", UNSET)

        save_task_draft_request = cls(
            campus=campus,
            category=category,
            completion_standard=completion_standard,
            deadline=deadline,
            delivery_deadline=delivery_deadline,
            delivery_location=delivery_location,
            description=description,
            location=location,
            matching_mode=matching_mode,
            requires_proof=requires_proof,
            reward_amount=reward_amount,
            reward_description=reward_description,
            reward_type=reward_type,
            route_hint=route_hint,
            title=title,
        )

        save_task_draft_request.additional_properties = d
        return save_task_draft_request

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
