from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="NotificationUnreadView")


@_attrs_define
class NotificationUnreadView:
    """
    Attributes:
        social (int):
        system (int):
        task (int):
        unread_count (int):
    """

    social: int
    system: int
    task: int
    unread_count: int
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        social = self.social

        system = self.system

        task = self.task

        unread_count = self.unread_count

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "social": social,
                "system": system,
                "task": task,
                "unreadCount": unread_count,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        social = d.pop("social")

        system = d.pop("system")

        task = d.pop("task")

        unread_count = d.pop("unreadCount")

        notification_unread_view = cls(
            social=social,
            system=system,
            task=task,
            unread_count=unread_count,
        )

        notification_unread_view.additional_properties = d
        return notification_unread_view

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
