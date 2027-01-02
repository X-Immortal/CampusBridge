from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="ReadAllNotificationsView")


@_attrs_define
class ReadAllNotificationsView:
    """
    Attributes:
        updated_count (int):
        updated_ids (list[UUID]):
    """

    updated_count: int
    updated_ids: list[UUID]
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        updated_count = self.updated_count

        updated_ids = []
        for updated_ids_item_data in self.updated_ids:
            updated_ids_item = str(updated_ids_item_data)
            updated_ids.append(updated_ids_item)

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "updatedCount": updated_count,
                "updatedIds": updated_ids,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        updated_count = d.pop("updatedCount")

        updated_ids = []
        _updated_ids = d.pop("updatedIds")
        for updated_ids_item_data in _updated_ids:
            updated_ids_item = UUID(updated_ids_item_data)

            updated_ids.append(updated_ids_item)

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
