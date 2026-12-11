from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="HomePostView")


@_attrs_define
class HomePostView:
    """
    Attributes:
        tags (list[str]):
        author_id (int | Unset):
        author_name (str | Unset):
        content (str | Unset):
        created_at (datetime.datetime | Unset):
        id (int | Unset):
        like_count (int | Unset):
        reply_count (int | Unset):
        title (str | Unset):
    """

    tags: list[str]
    author_id: int | Unset = UNSET
    author_name: str | Unset = UNSET
    content: str | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    like_count: int | Unset = UNSET
    reply_count: int | Unset = UNSET
    title: str | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        tags = self.tags

        author_id = self.author_id

        author_name = self.author_name

        content = self.content

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        id = self.id

        like_count = self.like_count

        reply_count = self.reply_count

        title = self.title

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "tags": tags,
            }
        )
        if author_id is not UNSET:
            field_dict["authorId"] = author_id
        if author_name is not UNSET:
            field_dict["authorName"] = author_name
        if content is not UNSET:
            field_dict["content"] = content
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if id is not UNSET:
            field_dict["id"] = id
        if like_count is not UNSET:
            field_dict["likeCount"] = like_count
        if reply_count is not UNSET:
            field_dict["replyCount"] = reply_count
        if title is not UNSET:
            field_dict["title"] = title

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        tags = cast(list[str], d.pop("tags"))

        author_id = d.pop("authorId", UNSET)

        author_name = d.pop("authorName", UNSET)

        content = d.pop("content", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        id = d.pop("id", UNSET)

        like_count = d.pop("likeCount", UNSET)

        reply_count = d.pop("replyCount", UNSET)

        title = d.pop("title", UNSET)

        home_post_view = cls(
            tags=tags,
            author_id=author_id,
            author_name=author_name,
            content=content,
            created_at=created_at,
            id=id,
            like_count=like_count,
            reply_count=reply_count,
            title=title,
        )

        home_post_view.additional_properties = d
        return home_post_view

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
