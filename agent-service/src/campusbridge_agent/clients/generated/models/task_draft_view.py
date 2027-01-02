from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.campus import Campus
from ..models.matching_mode import MatchingMode
from ..models.reward_type import RewardType
from ..models.task_category import TaskCategory

T = TypeVar("T", bound="TaskDraftView")


@_attrs_define
class TaskDraftView:
    """
    Attributes:
        campus (Campus | None):
        category (None | TaskCategory):
        completion_standard (None | str):
        created_at (datetime.datetime):
        deadline (datetime.datetime | None):
        delivery_deadline (datetime.datetime | None):
        delivery_location (None | str):
        description (None | str):
        draft_version (int):
        id (UUID):
        location (None | str):
        matching_mode (MatchingMode | None):
        requester_id (UUID):
        requires_proof (bool):
        reward_amount (int | None): 线上支付报酬金额（元）
        reward_description (None | str):
        reward_type (None | RewardType):
        route_hint (None | str):
        title (None | str):
        updated_at (datetime.datetime):
    """

    campus: Campus | None
    category: None | TaskCategory
    completion_standard: None | str
    created_at: datetime.datetime
    deadline: datetime.datetime | None
    delivery_deadline: datetime.datetime | None
    delivery_location: None | str
    description: None | str
    draft_version: int
    id: UUID
    location: None | str
    matching_mode: MatchingMode | None
    requester_id: UUID
    requires_proof: bool
    reward_amount: int | None
    reward_description: None | str
    reward_type: None | RewardType
    route_hint: None | str
    title: None | str
    updated_at: datetime.datetime
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        campus: None | str
        if isinstance(self.campus, Campus):
            campus = self.campus.value
        else:
            campus = self.campus

        category: None | str
        if isinstance(self.category, TaskCategory):
            category = self.category.value
        else:
            category = self.category

        completion_standard: None | str
        completion_standard = self.completion_standard

        created_at = self.created_at.isoformat()

        deadline: None | str
        if isinstance(self.deadline, datetime.datetime):
            deadline = self.deadline.isoformat()
        else:
            deadline = self.deadline

        delivery_deadline: None | str
        if isinstance(self.delivery_deadline, datetime.datetime):
            delivery_deadline = self.delivery_deadline.isoformat()
        else:
            delivery_deadline = self.delivery_deadline

        delivery_location: None | str
        delivery_location = self.delivery_location

        description: None | str
        description = self.description

        draft_version = self.draft_version

        id = str(self.id)

        location: None | str
        location = self.location

        matching_mode: None | str
        if isinstance(self.matching_mode, MatchingMode):
            matching_mode = self.matching_mode.value
        else:
            matching_mode = self.matching_mode

        requester_id = str(self.requester_id)

        requires_proof = self.requires_proof

        reward_amount: int | None
        reward_amount = self.reward_amount

        reward_description: None | str
        reward_description = self.reward_description

        reward_type: None | str
        if isinstance(self.reward_type, RewardType):
            reward_type = self.reward_type.value
        else:
            reward_type = self.reward_type

        route_hint: None | str
        route_hint = self.route_hint

        title: None | str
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
                "draftVersion": draft_version,
                "id": id,
                "location": location,
                "matchingMode": matching_mode,
                "requesterId": requester_id,
                "requiresProof": requires_proof,
                "rewardAmount": reward_amount,
                "rewardDescription": reward_description,
                "rewardType": reward_type,
                "routeHint": route_hint,
                "title": title,
                "updatedAt": updated_at,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)

        def _parse_campus(data: object) -> Campus | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                campus_type_0 = Campus(data)

                return campus_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(Campus | None, data)

        campus = _parse_campus(d.pop("campus"))

        def _parse_category(data: object) -> None | TaskCategory:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                category_type_0 = TaskCategory(data)

                return category_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | TaskCategory, data)

        category = _parse_category(d.pop("category"))

        def _parse_completion_standard(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        completion_standard = _parse_completion_standard(d.pop("completionStandard"))

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        def _parse_deadline(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                deadline_type_0 = datetime.datetime.fromisoformat(data)

                return deadline_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        deadline = _parse_deadline(d.pop("deadline"))

        def _parse_delivery_deadline(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                delivery_deadline_type_0 = datetime.datetime.fromisoformat(data)

                return delivery_deadline_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        delivery_deadline = _parse_delivery_deadline(d.pop("deliveryDeadline"))

        def _parse_delivery_location(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        delivery_location = _parse_delivery_location(d.pop("deliveryLocation"))

        def _parse_description(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        description = _parse_description(d.pop("description"))

        draft_version = d.pop("draftVersion")

        id = UUID(d.pop("id"))

        def _parse_location(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        location = _parse_location(d.pop("location"))

        def _parse_matching_mode(data: object) -> MatchingMode | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                matching_mode_type_0 = MatchingMode(data)

                return matching_mode_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(MatchingMode | None, data)

        matching_mode = _parse_matching_mode(d.pop("matchingMode"))

        requester_id = UUID(d.pop("requesterId"))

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

        def _parse_reward_type(data: object) -> None | RewardType:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                reward_type_type_0 = RewardType(data)

                return reward_type_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | RewardType, data)

        reward_type = _parse_reward_type(d.pop("rewardType"))

        def _parse_route_hint(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        route_hint = _parse_route_hint(d.pop("routeHint"))

        def _parse_title(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        title = _parse_title(d.pop("title"))

        updated_at = datetime.datetime.fromisoformat(d.pop("updatedAt"))

        task_draft_view = cls(
            campus=campus,
            category=category,
            completion_standard=completion_standard,
            created_at=created_at,
            deadline=deadline,
            delivery_deadline=delivery_deadline,
            delivery_location=delivery_location,
            description=description,
            draft_version=draft_version,
            id=id,
            location=location,
            matching_mode=matching_mode,
            requester_id=requester_id,
            requires_proof=requires_proof,
            reward_amount=reward_amount,
            reward_description=reward_description,
            reward_type=reward_type,
            route_hint=route_hint,
            title=title,
            updated_at=updated_at,
        )

        task_draft_view.additional_properties = d
        return task_draft_view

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
