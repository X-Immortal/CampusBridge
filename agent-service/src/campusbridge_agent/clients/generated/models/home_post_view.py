from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="HomePostView")


@_attrs_define
class HomePostView:
    """
    Attributes:
        author_id (UUID):
        author_name (None | str):
        content (str):
        created_at (datetime.datetime):
        id (UUID):
        like_count (int):
        reply_count (int):
        tags (list[str]):
        title (str):
    """

    author_id: UUID
    author_name: None | str
    content: str
    created_at: datetime.datetime
    id: UUID
    like_count: int
    reply_count: int
    tags: list[str]
    title: str
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        author_id = str(self.author_id)

        author_name: None | str
        author_name = self.author_name

        content = self.content

        created_at = self.created_at.isoformat()

        id = str(self.id)

        like_count = self.like_count

        reply_count = self.reply_count

        tags = self.tags

        title = self.title

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "authorId": author_id,
                "authorName": author_name,
                "content": content,
                "createdAt": created_at,
                "id": id,
                "likeCount": like_count,
                "replyCount": reply_count,
                "tags": tags,
                "title": title,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        author_id = UUID(d.pop("authorId"))

        def _parse_author_name(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        author_name = _parse_author_name(d.pop("authorName"))

        content = d.pop("content")

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        id = UUID(d.pop("id"))

        like_count = d.pop("likeCount")

        reply_count = d.pop("replyCount")

        tags = cast(list[str], d.pop("tags"))

        title = d.pop("title")

        home_post_view = cls(
            author_id=author_id,
            author_name=author_name,
            content=content,
            created_at=created_at,
            id=id,
            like_count=like_count,
            reply_count=reply_count,
            tags=tags,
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
