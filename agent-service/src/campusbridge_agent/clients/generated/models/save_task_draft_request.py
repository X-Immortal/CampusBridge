from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.campus import Campus
from ..models.matching_mode import MatchingMode
from ..models.reward_type import RewardType
from ..models.task_category import TaskCategory
from ..types import UNSET, Unset

T = TypeVar("T", bound="SaveTaskDraftRequest")


@_attrs_define
class SaveTaskDraftRequest:
    """可分次填写的任务草稿

    Attributes:
        campus (Campus | None | Unset):
        category (None | TaskCategory | Unset):
        completion_standard (None | str | Unset):
        deadline (datetime.datetime | None | Unset):
        delivery_deadline (datetime.datetime | None | Unset):
        delivery_location (None | str | Unset):
        description (None | str | Unset):
        location (None | str | Unset):
        matching_mode (MatchingMode | None | Unset): 省略时沿用品类默认模式
        requires_proof (bool | None | Unset):
        reward_amount (int | None | Unset): 线上支付任务正式提交时须填正整数金额（元）
        reward_description (None | str | Unset): 线下报酬正式提交时须填写说明，其他类型可留空
        reward_type (None | RewardType | Unset):
        route_hint (None | str | Unset): 私密交付提示，可填写联系方式
        title (None | str | Unset):
    """

    campus: Campus | None | Unset = UNSET
    category: None | TaskCategory | Unset = UNSET
    completion_standard: None | str | Unset = UNSET
    deadline: datetime.datetime | None | Unset = UNSET
    delivery_deadline: datetime.datetime | None | Unset = UNSET
    delivery_location: None | str | Unset = UNSET
    description: None | str | Unset = UNSET
    location: None | str | Unset = UNSET
    matching_mode: MatchingMode | None | Unset = UNSET
    requires_proof: bool | None | Unset = UNSET
    reward_amount: int | None | Unset = UNSET
    reward_description: None | str | Unset = UNSET
    reward_type: None | RewardType | Unset = UNSET
    route_hint: None | str | Unset = UNSET
    title: None | str | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        campus: None | str | Unset
        if isinstance(self.campus, Unset):
            campus = UNSET
        elif isinstance(self.campus, Campus):
            campus = self.campus.value
        else:
            campus = self.campus

        category: None | str | Unset
        if isinstance(self.category, Unset):
            category = UNSET
        elif isinstance(self.category, TaskCategory):
            category = self.category.value
        else:
            category = self.category

        completion_standard: None | str | Unset
        if isinstance(self.completion_standard, Unset):
            completion_standard = UNSET
        else:
            completion_standard = self.completion_standard

        deadline: None | str | Unset
        if isinstance(self.deadline, Unset):
            deadline = UNSET
        elif isinstance(self.deadline, datetime.datetime):
            deadline = self.deadline.isoformat()
        else:
            deadline = self.deadline

        delivery_deadline: None | str | Unset
        if isinstance(self.delivery_deadline, Unset):
            delivery_deadline = UNSET
        elif isinstance(self.delivery_deadline, datetime.datetime):
            delivery_deadline = self.delivery_deadline.isoformat()
        else:
            delivery_deadline = self.delivery_deadline

        delivery_location: None | str | Unset
        if isinstance(self.delivery_location, Unset):
            delivery_location = UNSET
        else:
            delivery_location = self.delivery_location

        description: None | str | Unset
        if isinstance(self.description, Unset):
            description = UNSET
        else:
            description = self.description

        location: None | str | Unset
        if isinstance(self.location, Unset):
            location = UNSET
        else:
            location = self.location

        matching_mode: None | str | Unset
        if isinstance(self.matching_mode, Unset):
            matching_mode = UNSET
        elif isinstance(self.matching_mode, MatchingMode):
            matching_mode = self.matching_mode.value
        else:
            matching_mode = self.matching_mode

        requires_proof: bool | None | Unset
        if isinstance(self.requires_proof, Unset):
            requires_proof = UNSET
        else:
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

        reward_type: None | str | Unset
        if isinstance(self.reward_type, Unset):
            reward_type = UNSET
        elif isinstance(self.reward_type, RewardType):
            reward_type = self.reward_type.value
        else:
            reward_type = self.reward_type

        route_hint: None | str | Unset
        if isinstance(self.route_hint, Unset):
            route_hint = UNSET
        else:
            route_hint = self.route_hint

        title: None | str | Unset
        if isinstance(self.title, Unset):
            title = UNSET
        else:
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

        def _parse_campus(data: object) -> Campus | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                campus_type_0 = Campus(data)

                return campus_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(Campus | None | Unset, data)

        campus = _parse_campus(d.pop("campus", UNSET))

        def _parse_category(data: object) -> None | TaskCategory | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                category_type_0 = TaskCategory(data)

                return category_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | TaskCategory | Unset, data)

        category = _parse_category(d.pop("category", UNSET))

        def _parse_completion_standard(data: object) -> None | str | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(None | str | Unset, data)

        completion_standard = _parse_completion_standard(
            d.pop("completionStandard", UNSET)
        )

        def _parse_deadline(data: object) -> datetime.datetime | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                deadline_type_0 = datetime.datetime.fromisoformat(data)

                return deadline_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None | Unset, data)

        deadline = _parse_deadline(d.pop("deadline", UNSET))

        def _parse_delivery_deadline(data: object) -> datetime.datetime | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                delivery_deadline_type_0 = datetime.datetime.fromisoformat(data)

                return delivery_deadline_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None | Unset, data)

        delivery_deadline = _parse_delivery_deadline(d.pop("deliveryDeadline", UNSET))

        def _parse_delivery_location(data: object) -> None | str | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(None | str | Unset, data)

        delivery_location = _parse_delivery_location(d.pop("deliveryLocation", UNSET))

        def _parse_description(data: object) -> None | str | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(None | str | Unset, data)

        description = _parse_description(d.pop("description", UNSET))

        def _parse_location(data: object) -> None | str | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(None | str | Unset, data)

        location = _parse_location(d.pop("location", UNSET))

        def _parse_matching_mode(data: object) -> MatchingMode | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                matching_mode_type_0 = MatchingMode(data)

                return matching_mode_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(MatchingMode | None | Unset, data)

        matching_mode = _parse_matching_mode(d.pop("matchingMode", UNSET))

        def _parse_requires_proof(data: object) -> bool | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(bool | None | Unset, data)

        requires_proof = _parse_requires_proof(d.pop("requiresProof", UNSET))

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

        def _parse_reward_type(data: object) -> None | RewardType | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                reward_type_type_0 = RewardType(data)

                return reward_type_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | RewardType | Unset, data)

        reward_type = _parse_reward_type(d.pop("rewardType", UNSET))

        def _parse_route_hint(data: object) -> None | str | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(None | str | Unset, data)

        route_hint = _parse_route_hint(d.pop("routeHint", UNSET))

        def _parse_title(data: object) -> None | str | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(None | str | Unset, data)

        title = _parse_title(d.pop("title", UNSET))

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
