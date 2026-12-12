from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.post_view_status import PostViewStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="PostView")


@_attrs_define
class PostView:
    """帖子视图

    Attributes:
        tags (list[str]):
        author_avatar_url (str | Unset):
        author_id (int | Unset):
        author_name (str | Unset):
        content (str | Unset):
        cover_url (str | Unset): 首图地址，按图片顺序取第一张；无配图时为空
        created_at (datetime.datetime | Unset):
        id (int | Unset):
        image_count (int | Unset): 配图数量
        like_count (int | Unset):
        mark_count (int | Unset):
        pinned_reply_id (int | Unset):
        reply_count (int | Unset):
        status (PostViewStatus | Unset): 帖子可见性与状态
        title (str | Unset):
        updated_at (datetime.datetime | Unset):
        viewer_liked (bool | Unset):
        viewer_marked (bool | Unset):
    """

    tags: list[str]
    author_avatar_url: str | Unset = UNSET
    author_id: int | Unset = UNSET
    author_name: str | Unset = UNSET
    content: str | Unset = UNSET
    cover_url: str | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    image_count: int | Unset = UNSET
    like_count: int | Unset = UNSET
    mark_count: int | Unset = UNSET
    pinned_reply_id: int | Unset = UNSET
    reply_count: int | Unset = UNSET
    status: PostViewStatus | Unset = UNSET
    title: str | Unset = UNSET
    updated_at: datetime.datetime | Unset = UNSET
    viewer_liked: bool | Unset = UNSET
    viewer_marked: bool | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        tags = self.tags

        author_avatar_url = self.author_avatar_url

        author_id = self.author_id

        author_name = self.author_name

        content = self.content

        cover_url = self.cover_url

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        id = self.id

        image_count = self.image_count

        like_count = self.like_count

        mark_count = self.mark_count

        pinned_reply_id = self.pinned_reply_id

        reply_count = self.reply_count

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        title = self.title

        updated_at: str | Unset = UNSET
        if not isinstance(self.updated_at, Unset):
            updated_at = self.updated_at.isoformat()

        viewer_liked = self.viewer_liked

        viewer_marked = self.viewer_marked

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "tags": tags,
            }
        )
        if author_avatar_url is not UNSET:
            field_dict["authorAvatarUrl"] = author_avatar_url
        if author_id is not UNSET:
            field_dict["authorId"] = author_id
        if author_name is not UNSET:
            field_dict["authorName"] = author_name
        if content is not UNSET:
            field_dict["content"] = content
        if cover_url is not UNSET:
            field_dict["coverUrl"] = cover_url
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if id is not UNSET:
            field_dict["id"] = id
        if image_count is not UNSET:
            field_dict["imageCount"] = image_count
        if like_count is not UNSET:
            field_dict["likeCount"] = like_count
        if mark_count is not UNSET:
            field_dict["markCount"] = mark_count
        if pinned_reply_id is not UNSET:
            field_dict["pinnedReplyId"] = pinned_reply_id
        if reply_count is not UNSET:
            field_dict["replyCount"] = reply_count
        if status is not UNSET:
            field_dict["status"] = status
        if title is not UNSET:
            field_dict["title"] = title
        if updated_at is not UNSET:
            field_dict["updatedAt"] = updated_at
        if viewer_liked is not UNSET:
            field_dict["viewerLiked"] = viewer_liked
        if viewer_marked is not UNSET:
            field_dict["viewerMarked"] = viewer_marked

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        tags = cast(list[str], d.pop("tags"))

        author_avatar_url = d.pop("authorAvatarUrl", UNSET)

        author_id = d.pop("authorId", UNSET)

        author_name = d.pop("authorName", UNSET)

        content = d.pop("content", UNSET)

        cover_url = d.pop("coverUrl", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        id = d.pop("id", UNSET)

        image_count = d.pop("imageCount", UNSET)

        like_count = d.pop("likeCount", UNSET)

        mark_count = d.pop("markCount", UNSET)

        pinned_reply_id = d.pop("pinnedReplyId", UNSET)

        reply_count = d.pop("replyCount", UNSET)

        _status = d.pop("status", UNSET)
        status: PostViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = PostViewStatus(_status)

        title = d.pop("title", UNSET)

        _updated_at = d.pop("updatedAt", UNSET)
        updated_at: datetime.datetime | Unset
        if isinstance(_updated_at, Unset):
            updated_at = UNSET
        else:
            updated_at = datetime.datetime.fromisoformat(_updated_at)

        viewer_liked = d.pop("viewerLiked", UNSET)

        viewer_marked = d.pop("viewerMarked", UNSET)

        post_view = cls(
            tags=tags,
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
