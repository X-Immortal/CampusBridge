from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="DashboardTrend")


@_attrs_define
class DashboardTrend:
    """
    Attributes:
        days (list[str]):
        new_posts (list[int]):
        new_tasks (list[int]):
        new_users (list[int]):
    """

    days: list[str]
    new_posts: list[int]
    new_tasks: list[int]
    new_users: list[int]
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        days = self.days

        new_posts = self.new_posts

        new_tasks = self.new_tasks

        new_users = self.new_users

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "days": days,
                "newPosts": new_posts,
                "newTasks": new_tasks,
                "newUsers": new_users,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        days = cast(list[str], d.pop("days"))

        new_posts = cast(list[int], d.pop("newPosts"))

        new_tasks = cast(list[int], d.pop("newTasks"))

        new_users = cast(list[int], d.pop("newUsers"))

        dashboard_trend = cls(
            days=days,
            new_posts=new_posts,
            new_tasks=new_tasks,
            new_users=new_users,
        )

        dashboard_trend.additional_properties = d
        return dashboard_trend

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
