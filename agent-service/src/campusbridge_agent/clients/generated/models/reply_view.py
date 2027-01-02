from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.reply_view_status import ReplyViewStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="ReplyView")


@_attrs_define
class ReplyView:
    """帖子回复

    Attributes:
        author_avatar_url (None | str):
        author_id (UUID):
        author_name (None | str):
        child_count (int):
        child_preview (list[ReplyView]):
        content (str):
        created_at (datetime.datetime):
        id (UUID):
        like_count (int):
        liked_by_current_user (bool):
        parent_author_name (None | str):
        parent_reply_id (None | UUID):
        post_id (UUID):
        root_reply_id (None | UUID):
        status (ReplyViewStatus):
        parent_content_preview (str | Unset): 我的回复中直接引用的可见评论摘要
    """

    author_avatar_url: None | str
    author_id: UUID
    author_name: None | str
    child_count: int
    child_preview: list[ReplyView]
    content: str
    created_at: datetime.datetime
    id: UUID
    like_count: int
    liked_by_current_user: bool
    parent_author_name: None | str
    parent_reply_id: None | UUID
    post_id: UUID
    root_reply_id: None | UUID
    status: ReplyViewStatus
    parent_content_preview: str | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        author_avatar_url: None | str
        author_avatar_url = self.author_avatar_url

        author_id = str(self.author_id)

        author_name: None | str
        author_name = self.author_name

        child_count = self.child_count

        child_preview = []
        for child_preview_item_data in self.child_preview:
            child_preview_item = child_preview_item_data.to_dict()
            child_preview.append(child_preview_item)

        content = self.content

        created_at = self.created_at.isoformat()

        id = str(self.id)

        like_count = self.like_count

        liked_by_current_user = self.liked_by_current_user

        parent_author_name: None | str
        parent_author_name = self.parent_author_name

        parent_reply_id: None | str
        if isinstance(self.parent_reply_id, UUID):
            parent_reply_id = str(self.parent_reply_id)
        else:
            parent_reply_id = self.parent_reply_id

        post_id = str(self.post_id)

        root_reply_id: None | str
        if isinstance(self.root_reply_id, UUID):
            root_reply_id = str(self.root_reply_id)
        else:
            root_reply_id = self.root_reply_id

        status = self.status.value

        parent_content_preview = self.parent_content_preview

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "authorAvatarUrl": author_avatar_url,
                "authorId": author_id,
                "authorName": author_name,
                "childCount": child_count,
                "childPreview": child_preview,
                "content": content,
                "createdAt": created_at,
                "id": id,
                "likeCount": like_count,
                "likedByCurrentUser": liked_by_current_user,
                "parentAuthorName": parent_author_name,
                "parentReplyId": parent_reply_id,
                "postId": post_id,
                "rootReplyId": root_reply_id,
                "status": status,
            }
        )
        if parent_content_preview is not UNSET:
            field_dict["parentContentPreview"] = parent_content_preview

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

        child_count = d.pop("childCount")

        child_preview = []
        _child_preview = d.pop("childPreview")
        for child_preview_item_data in _child_preview:
            child_preview_item = ReplyView.from_dict(child_preview_item_data)

            child_preview.append(child_preview_item)

        content = d.pop("content")

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        id = UUID(d.pop("id"))

        like_count = d.pop("likeCount")

        liked_by_current_user = d.pop("likedByCurrentUser")

        def _parse_parent_author_name(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        parent_author_name = _parse_parent_author_name(d.pop("parentAuthorName"))

        def _parse_parent_reply_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                parent_reply_id_type_0 = UUID(data)

                return parent_reply_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        parent_reply_id = _parse_parent_reply_id(d.pop("parentReplyId"))

        post_id = UUID(d.pop("postId"))

        def _parse_root_reply_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                root_reply_id_type_0 = UUID(data)

                return root_reply_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        root_reply_id = _parse_root_reply_id(d.pop("rootReplyId"))

        status = ReplyViewStatus(d.pop("status"))

        parent_content_preview = d.pop("parentContentPreview", UNSET)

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
            parent_reply_id=parent_reply_id,
            post_id=post_id,
            root_reply_id=root_reply_id,
            status=status,
            parent_content_preview=parent_content_preview,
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
