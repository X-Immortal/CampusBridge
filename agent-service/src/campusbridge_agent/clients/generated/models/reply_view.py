from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.reply_view_status import ReplyViewStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="ReplyView")


@_attrs_define
class ReplyView:
    """帖子回复

    Attributes:
        author_avatar_url (str | Unset):
        author_id (int | Unset):
        author_name (str | Unset):
        child_count (int | Unset):
        child_preview (list[ReplyView] | Unset):
        content (str | Unset):
        created_at (datetime.datetime | Unset):
        id (int | Unset):
        like_count (int | Unset):
        liked_by_current_user (bool | Unset):
        parent_author_name (str | Unset):
        parent_content_preview (str | Unset): 我的回复中直接引用的可见评论摘要
        parent_reply_id (int | Unset):
        post_id (int | Unset):
        root_reply_id (int | Unset):
        status (ReplyViewStatus | Unset):
    """

    author_avatar_url: str | Unset = UNSET
    author_id: int | Unset = UNSET
    author_name: str | Unset = UNSET
    child_count: int | Unset = UNSET
    child_preview: list[ReplyView] | Unset = UNSET
    content: str | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    like_count: int | Unset = UNSET
    liked_by_current_user: bool | Unset = UNSET
    parent_author_name: str | Unset = UNSET
    parent_content_preview: str | Unset = UNSET
    parent_reply_id: int | Unset = UNSET
    post_id: int | Unset = UNSET
    root_reply_id: int | Unset = UNSET
    status: ReplyViewStatus | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        author_avatar_url = self.author_avatar_url

        author_id = self.author_id

        author_name = self.author_name

        child_count = self.child_count

        child_preview: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.child_preview, Unset):
            child_preview = []
            for child_preview_item_data in self.child_preview:
                child_preview_item = child_preview_item_data.to_dict()
                child_preview.append(child_preview_item)

        content = self.content

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        id = self.id

        like_count = self.like_count

        liked_by_current_user = self.liked_by_current_user

        parent_author_name = self.parent_author_name

        parent_content_preview = self.parent_content_preview

        parent_reply_id = self.parent_reply_id

        post_id = self.post_id

        root_reply_id = self.root_reply_id

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if author_avatar_url is not UNSET:
            field_dict["authorAvatarUrl"] = author_avatar_url
        if author_id is not UNSET:
            field_dict["authorId"] = author_id
        if author_name is not UNSET:
            field_dict["authorName"] = author_name
        if child_count is not UNSET:
            field_dict["childCount"] = child_count
        if child_preview is not UNSET:
            field_dict["childPreview"] = child_preview
        if content is not UNSET:
            field_dict["content"] = content
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if id is not UNSET:
            field_dict["id"] = id
        if like_count is not UNSET:
            field_dict["likeCount"] = like_count
        if liked_by_current_user is not UNSET:
            field_dict["likedByCurrentUser"] = liked_by_current_user
        if parent_author_name is not UNSET:
            field_dict["parentAuthorName"] = parent_author_name
        if parent_content_preview is not UNSET:
            field_dict["parentContentPreview"] = parent_content_preview
        if parent_reply_id is not UNSET:
            field_dict["parentReplyId"] = parent_reply_id
        if post_id is not UNSET:
            field_dict["postId"] = post_id
        if root_reply_id is not UNSET:
            field_dict["rootReplyId"] = root_reply_id
        if status is not UNSET:
            field_dict["status"] = status

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        author_avatar_url = d.pop("authorAvatarUrl", UNSET)

        author_id = d.pop("authorId", UNSET)

        author_name = d.pop("authorName", UNSET)

        child_count = d.pop("childCount", UNSET)

        _child_preview = d.pop("childPreview", UNSET)
        child_preview: list[ReplyView] | Unset = UNSET
        if _child_preview is not UNSET:
            child_preview = []
            for child_preview_item_data in _child_preview:
                child_preview_item = ReplyView.from_dict(child_preview_item_data)

                child_preview.append(child_preview_item)

        content = d.pop("content", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        id = d.pop("id", UNSET)

        like_count = d.pop("likeCount", UNSET)

        liked_by_current_user = d.pop("likedByCurrentUser", UNSET)

        parent_author_name = d.pop("parentAuthorName", UNSET)

        parent_content_preview = d.pop("parentContentPreview", UNSET)

        parent_reply_id = d.pop("parentReplyId", UNSET)

        post_id = d.pop("postId", UNSET)

        root_reply_id = d.pop("rootReplyId", UNSET)

        _status = d.pop("status", UNSET)
        status: ReplyViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = ReplyViewStatus(_status)

        reply_view = cls(
            author_avatar_url=author_avatar_url,
            author_id=author_id,
            author_name=author_name,
            child_count=child_count,
            child_preview=child_preview,
            content=content,
            created_at=created_at,
            id=id,
            like_count=like_count,
            liked_by_current_user=liked_by_current_user,
            parent_author_name=parent_author_name,
            parent_content_preview=parent_content_preview,
            parent_reply_id=parent_reply_id,
            post_id=post_id,
            root_reply_id=root_reply_id,
            status=status,
        )

        reply_view.additional_properties = d
        return reply_view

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
