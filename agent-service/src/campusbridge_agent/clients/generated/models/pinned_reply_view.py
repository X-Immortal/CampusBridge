from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="PinnedReplyView")


@_attrs_define
class PinnedReplyView:
    """
    Attributes:
        pinned_reply_id (UUID):
        post_id (UUID):
    """

    pinned_reply_id: UUID
    post_id: UUID
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        pinned_reply_id = str(self.pinned_reply_id)

        post_id = str(self.post_id)

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "pinnedReplyId": pinned_reply_id,
                "postId": post_id,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        pinned_reply_id = UUID(d.pop("pinnedReplyId"))

        post_id = UUID(d.pop("postId"))

        pinned_reply_view = cls(
            pinned_reply_id=pinned_reply_id,
            post_id=post_id,
        )

        pinned_reply_view.additional_properties = d
        return pinned_reply_view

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
