from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="ReplyLocation")


@_attrs_define
class ReplyLocation:
    """回复在公开讨论中的位置，偏移量从 0 开始，一级回复没有楼内偏移量

    Attributes:
        child_offset (int | None):
        root_id (UUID):
        root_offset (int):
    """

    child_offset: int | None
    root_id: UUID
    root_offset: int
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        child_offset: int | None
        child_offset = self.child_offset

        root_id = str(self.root_id)

        root_offset = self.root_offset

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "childOffset": child_offset,
                "rootId": root_id,
                "rootOffset": root_offset,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)

        def _parse_child_offset(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        child_offset = _parse_child_offset(d.pop("childOffset"))

        root_id = UUID(d.pop("rootId"))

        root_offset = d.pop("rootOffset")

        reply_location = cls(
            child_offset=child_offset,
            root_id=root_id,
            root_offset=root_offset,
        )

        reply_location.additional_properties = d
        return reply_location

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
