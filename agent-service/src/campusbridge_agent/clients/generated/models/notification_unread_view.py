from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="NotificationUnreadView")


@_attrs_define
class NotificationUnreadView:
    """
    Attributes:
        social (int | Unset):
        system (int | Unset):
        task (int | Unset):
        unread_count (int | Unset):
    """

    social: int | Unset = UNSET
    system: int | Unset = UNSET
    task: int | Unset = UNSET
    unread_count: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        social = self.social

        system = self.system

        task = self.task

        unread_count = self.unread_count

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if social is not UNSET:
            field_dict["social"] = social
        if system is not UNSET:
            field_dict["system"] = system
        if task is not UNSET:
            field_dict["task"] = task
        if unread_count is not UNSET:
            field_dict["unreadCount"] = unread_count

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        social = d.pop("social", UNSET)

        system = d.pop("system", UNSET)

        task = d.pop("task", UNSET)

        unread_count = d.pop("unreadCount", UNSET)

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
