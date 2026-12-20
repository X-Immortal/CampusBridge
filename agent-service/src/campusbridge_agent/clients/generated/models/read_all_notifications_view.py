from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="ReadAllNotificationsView")


@_attrs_define
class ReadAllNotificationsView:
    """
    Attributes:
        updated_count (int | Unset):
        updated_ids (list[int] | Unset):
    """

    updated_count: int | Unset = UNSET
    updated_ids: list[int] | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        updated_count = self.updated_count

        updated_ids: list[int] | Unset = UNSET
        if not isinstance(self.updated_ids, Unset):
            updated_ids = self.updated_ids

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if updated_count is not UNSET:
            field_dict["updatedCount"] = updated_count
        if updated_ids is not UNSET:
            field_dict["updatedIds"] = updated_ids

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        updated_count = d.pop("updatedCount", UNSET)

        updated_ids = cast(list[int], d.pop("updatedIds", UNSET))

        read_all_notifications_view = cls(
            updated_count=updated_count,
            updated_ids=updated_ids,
        )

        read_all_notifications_view.additional_properties = d
        return read_all_notifications_view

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
