from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.my_task_application_view import MyTaskApplicationView


T = TypeVar("T", bound="PagedResultMyTaskApplicationView")


@_attrs_define
class PagedResultMyTaskApplicationView:
    """按页返回的查询结果

    Attributes:
        items (list[MyTaskApplicationView] | Unset):
        page (int | Unset):
        size (int | Unset):
        total (int | Unset):
    """

    items: list[MyTaskApplicationView] | Unset = UNSET
    page: int | Unset = UNSET
    size: int | Unset = UNSET
    total: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        items: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.items, Unset):
            items = []
            for items_item_data in self.items:
                items_item = items_item_data.to_dict()
                items.append(items_item)

        page = self.page

        size = self.size

        total = self.total

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if items is not UNSET:
            field_dict["items"] = items
        if page is not UNSET:
            field_dict["page"] = page
        if size is not UNSET:
            field_dict["size"] = size
        if total is not UNSET:
            field_dict["total"] = total

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.my_task_application_view import MyTaskApplicationView

        d = dict(src_dict)
        _items = d.pop("items", UNSET)
        items: list[MyTaskApplicationView] | Unset = UNSET
        if _items is not UNSET:
            items = []
            for items_item_data in _items:
                items_item = MyTaskApplicationView.from_dict(items_item_data)

                items.append(items_item)

        page = d.pop("page", UNSET)

        size = d.pop("size", UNSET)

        total = d.pop("total", UNSET)

        paged_result_my_task_application_view = cls(
            items=items,
            page=page,
            size=size,
            total=total,
        )

        paged_result_my_task_application_view.additional_properties = d
        return paged_result_my_task_application_view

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
