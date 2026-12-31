from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.dashboard_todo_type import DashboardTodoType

T = TypeVar("T", bound="DashboardTodo")


@_attrs_define
class DashboardTodo:
    """
    Attributes:
        count (int):
        label (str):
        route (str):
        type_ (DashboardTodoType):
    """

    count: int
    label: str
    route: str
    type_: DashboardTodoType
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        count = self.count

        label = self.label

        route = self.route

        type_ = self.type_.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "count": count,
                "label": label,
                "route": route,
                "type": type_,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        count = d.pop("count")

        label = d.pop("label")

        route = d.pop("route")

        type_ = DashboardTodoType(d.pop("type"))

        dashboard_todo = cls(
            count=count,
            label=label,
            route=route,
            type_=type_,
        )

        dashboard_todo.additional_properties = d
        return dashboard_todo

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
