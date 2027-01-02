from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="CreateReplyRequest")


@_attrs_define
class CreateReplyRequest:
    """帖子回复字段

    Attributes:
        content (str):
        parent_reply_id (None | Unset | UUID):
    """

    content: str
    parent_reply_id: None | Unset | UUID = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        content = self.content

        parent_reply_id: None | str | Unset
        if isinstance(self.parent_reply_id, Unset):
            parent_reply_id = UNSET
        elif isinstance(self.parent_reply_id, UUID):
            parent_reply_id = str(self.parent_reply_id)
        else:
            parent_reply_id = self.parent_reply_id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "content": content,
            }
        )
        if parent_reply_id is not UNSET:
            field_dict["parentReplyId"] = parent_reply_id

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        content = d.pop("content")

        def _parse_parent_reply_id(data: object) -> None | Unset | UUID:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                parent_reply_id_type_0 = UUID(data)

                return parent_reply_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | Unset | UUID, data)

        parent_reply_id = _parse_parent_reply_id(d.pop("parentReplyId", UNSET))

        create_reply_request = cls(
            content=content,
            parent_reply_id=parent_reply_id,
        )

        create_reply_request.additional_properties = d
        return create_reply_request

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
