from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.post_view_status import PostViewStatus

T = TypeVar("T", bound="PostView")


@_attrs_define
class PostView:
    """帖子视图

    Attributes:
        author_avatar_url (None | str):
        author_id (UUID):
        author_name (None | str):
        content (str):
        cover_url (None | str): 首图地址，按图片顺序取第一张；无配图时为空
        created_at (datetime.datetime):
        id (UUID):
        image_count (int): 配图数量
        like_count (int):
        mark_count (int):
        pinned_reply_id (None | UUID):
        reply_count (int):
        status (PostViewStatus): 帖子可见性与状态
        tags (list[str]):
        title (str):
        updated_at (datetime.datetime):
        viewer_liked (bool | None):
        viewer_marked (bool | None):
    """

    author_avatar_url: None | str
    author_id: UUID
    author_name: None | str
    content: str
    cover_url: None | str
    created_at: datetime.datetime
    id: UUID
    image_count: int
    like_count: int
    mark_count: int
    pinned_reply_id: None | UUID
    reply_count: int
    status: PostViewStatus
    tags: list[str]
    title: str
    updated_at: datetime.datetime
    viewer_liked: bool | None
    viewer_marked: bool | None
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        author_avatar_url: None | str
        author_avatar_url = self.author_avatar_url

        author_id = str(self.author_id)

        author_name: None | str
        author_name = self.author_name

        content = self.content

        cover_url: None | str
        cover_url = self.cover_url

        created_at = self.created_at.isoformat()

        id = str(self.id)

        image_count = self.image_count

        like_count = self.like_count

        mark_count = self.mark_count

        pinned_reply_id: None | str
        if isinstance(self.pinned_reply_id, UUID):
            pinned_reply_id = str(self.pinned_reply_id)
        else:
            pinned_reply_id = self.pinned_reply_id

        reply_count = self.reply_count

        status = self.status.value

        tags = self.tags

        title = self.title

        updated_at = self.updated_at.isoformat()

        viewer_liked: bool | None
        viewer_liked = self.viewer_liked

        viewer_marked: bool | None
        viewer_marked = self.viewer_marked

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "authorAvatarUrl": author_avatar_url,
                "authorId": author_id,
                "authorName": author_name,
                "content": content,
                "coverUrl": cover_url,
                "createdAt": created_at,
                "id": id,
                "imageCount": image_count,
                "likeCount": like_count,
                "markCount": mark_count,
                "pinnedReplyId": pinned_reply_id,
                "replyCount": reply_count,
                "status": status,
                "tags": tags,
                "title": title,
                "updatedAt": updated_at,
                "viewerLiked": viewer_liked,
                "viewerMarked": viewer_marked,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)

        def _parse_author_avatar_url(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        author_avatar_url = _parse_author_avatar_url(d.pop("authorAvatarUrl"))

        author_id = UUID(d.pop("authorId"))

        def _parse_author_name(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        author_name = _parse_author_name(d.pop("authorName"))

        content = d.pop("content")

        def _parse_cover_url(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        cover_url = _parse_cover_url(d.pop("coverUrl"))

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        id = UUID(d.pop("id"))

        image_count = d.pop("imageCount")

        like_count = d.pop("likeCount")

        mark_count = d.pop("markCount")

        def _parse_pinned_reply_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                pinned_reply_id_type_0 = UUID(data)

                return pinned_reply_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        pinned_reply_id = _parse_pinned_reply_id(d.pop("pinnedReplyId"))

        reply_count = d.pop("replyCount")

        status = PostViewStatus(d.pop("status"))

        tags = cast(list[str], d.pop("tags"))

        title = d.pop("title")

        updated_at = datetime.datetime.fromisoformat(d.pop("updatedAt"))

        def _parse_viewer_liked(data: object) -> bool | None:
            if data is None:
                return data
            return cast(bool | None, data)

        viewer_liked = _parse_viewer_liked(d.pop("viewerLiked"))

        def _parse_viewer_marked(data: object) -> bool | None:
            if data is None:
                return data
            return cast(bool | None, data)

        viewer_marked = _parse_viewer_marked(d.pop("viewerMarked"))

        post_view = cls(
            author_avatar_url=author_avatar_url,
            author_id=author_id,
            author_name=author_name,
            content=content,
            cover_url=cover_url,
            created_at=created_at,
            id=id,
            image_count=image_count,
            like_count=like_count,
            mark_count=mark_count,
            pinned_reply_id=pinned_reply_id,
            reply_count=reply_count,
            status=status,
            tags=tags,
            title=title,
            updated_at=updated_at,
            viewer_liked=viewer_liked,
            viewer_marked=viewer_marked,
        )

        post_view.additional_properties = d
        return post_view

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
