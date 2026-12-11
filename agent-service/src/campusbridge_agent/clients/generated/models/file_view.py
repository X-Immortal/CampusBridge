from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="FileView")


@_attrs_define
class FileView:
    """
    Attributes:
        content_type (str | Unset):
        file_name (str | Unset):
        file_url (str | Unset):
        id (int | Unset):
        size (int | Unset):
    """

    content_type: str | Unset = UNSET
    file_name: str | Unset = UNSET
    file_url: str | Unset = UNSET
    id: int | Unset = UNSET
    size: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        content_type = self.content_type

        file_name = self.file_name

        file_url = self.file_url

        id = self.id

        size = self.size

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if content_type is not UNSET:
            field_dict["contentType"] = content_type
        if file_name is not UNSET:
            field_dict["fileName"] = file_name
        if file_url is not UNSET:
            field_dict["fileUrl"] = file_url
        if id is not UNSET:
            field_dict["id"] = id
        if size is not UNSET:
            field_dict["size"] = size

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        content_type = d.pop("contentType", UNSET)

        file_name = d.pop("fileName", UNSET)

        file_url = d.pop("fileUrl", UNSET)

        id = d.pop("id", UNSET)

        size = d.pop("size", UNSET)

        file_view = cls(
            content_type=content_type,
            file_name=file_name,
            file_url=file_url,
            id=id,
            size=size,
        )

        file_view.additional_properties = d
        return file_view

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
