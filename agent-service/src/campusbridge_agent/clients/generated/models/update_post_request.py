from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="UpdatePostRequest")


@_attrs_define
class UpdatePostRequest:
    """帖子编辑字段

    Attributes:
        content (str):
        tags (list[str]): 话题标签，去除首尾空白并去重
        title (str):
        keep_file_ids (list[UUID] | None | Unset): 按显示顺序保留的本帖图片编号
    """

    content: str
    tags: list[str]
    title: str
    keep_file_ids: list[UUID] | None | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        content = self.content

        tags = self.tags

        title = self.title

        keep_file_ids: list[str] | None | Unset
        if isinstance(self.keep_file_ids, Unset):
            keep_file_ids = UNSET
        elif isinstance(self.keep_file_ids, list):
            keep_file_ids = []
            for keep_file_ids_type_0_item_data in self.keep_file_ids:
                keep_file_ids_type_0_item = str(keep_file_ids_type_0_item_data)
                keep_file_ids.append(keep_file_ids_type_0_item)

        else:
            keep_file_ids = self.keep_file_ids

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "content": content,
                "tags": tags,
                "title": title,
            }
        )
        if keep_file_ids is not UNSET:
            field_dict["keepFileIds"] = keep_file_ids

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        content = d.pop("content")

        tags = cast(list[str], d.pop("tags"))

        title = d.pop("title")

        def _parse_keep_file_ids(data: object) -> list[UUID] | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, list):
                    raise TypeError()
                keep_file_ids_type_0 = []
                _keep_file_ids_type_0 = data
                for keep_file_ids_type_0_item_data in _keep_file_ids_type_0:
                    keep_file_ids_type_0_item = UUID(keep_file_ids_type_0_item_data)

                    keep_file_ids_type_0.append(keep_file_ids_type_0_item)

                return keep_file_ids_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(list[UUID] | None | Unset, data)

        keep_file_ids = _parse_keep_file_ids(d.pop("keepFileIds", UNSET))

        update_post_request = cls(
            content=content,
            tags=tags,
            title=title,
            keep_file_ids=keep_file_ids,
        )

        update_post_request.additional_properties = d
        return update_post_request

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
