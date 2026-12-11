from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.file_view import FileView


T = TypeVar("T", bound="Evidence")


@_attrs_define
class Evidence:
    """
    Attributes:
        created_at (datetime.datetime | Unset):
        file (FileView | Unset):
        note (str | Unset):
        uploader_id (int | Unset):
    """

    created_at: datetime.datetime | Unset = UNSET
    file: FileView | Unset = UNSET
    note: str | Unset = UNSET
    uploader_id: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        file: dict[str, Any] | Unset = UNSET
        if not isinstance(self.file, Unset):
            file = self.file.to_dict()

        note = self.note

        uploader_id = self.uploader_id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if file is not UNSET:
            field_dict["file"] = file
        if note is not UNSET:
            field_dict["note"] = note
        if uploader_id is not UNSET:
            field_dict["uploaderId"] = uploader_id

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.file_view import FileView

        d = dict(src_dict)
        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        _file = d.pop("file", UNSET)
        file: FileView | Unset
        if isinstance(_file, Unset):
            file = UNSET
        else:
            file = FileView.from_dict(_file)

        note = d.pop("note", UNSET)

        uploader_id = d.pop("uploaderId", UNSET)

        evidence = cls(
            created_at=created_at,
            file=file,
            note=note,
            uploader_id=uploader_id,
        )

        evidence.additional_properties = d
        return evidence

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
