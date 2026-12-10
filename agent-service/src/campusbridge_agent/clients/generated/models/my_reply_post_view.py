from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.post_view import PostView
    from ..models.reply_view import ReplyView


T = TypeVar("T", bound="MyReplyPostView")


@_attrs_define
class MyReplyPostView:
    """
    Attributes:
        last_reply_at (datetime.datetime | Unset):
        post (PostView | Unset): 帖子视图
        replies (list[ReplyView] | Unset):
        reply_total (int | Unset):
    """

    last_reply_at: datetime.datetime | Unset = UNSET
    post: PostView | Unset = UNSET
    replies: list[ReplyView] | Unset = UNSET
    reply_total: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        last_reply_at: str | Unset = UNSET
        if not isinstance(self.last_reply_at, Unset):
            last_reply_at = self.last_reply_at.isoformat()

        post: dict[str, Any] | Unset = UNSET
        if not isinstance(self.post, Unset):
            post = self.post.to_dict()

        replies: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.replies, Unset):
            replies = []
            for replies_item_data in self.replies:
                replies_item = replies_item_data.to_dict()
                replies.append(replies_item)

        reply_total = self.reply_total

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if last_reply_at is not UNSET:
            field_dict["lastReplyAt"] = last_reply_at
        if post is not UNSET:
            field_dict["post"] = post
        if replies is not UNSET:
            field_dict["replies"] = replies
        if reply_total is not UNSET:
            field_dict["replyTotal"] = reply_total

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.post_view import PostView
        from ..models.reply_view import ReplyView

        d = dict(src_dict)
        _last_reply_at = d.pop("lastReplyAt", UNSET)
        last_reply_at: datetime.datetime | Unset
        if isinstance(_last_reply_at, Unset):
            last_reply_at = UNSET
        else:
            last_reply_at = datetime.datetime.fromisoformat(_last_reply_at)

        _post = d.pop("post", UNSET)
        post: PostView | Unset
        if isinstance(_post, Unset):
            post = UNSET
        else:
            post = PostView.from_dict(_post)

        _replies = d.pop("replies", UNSET)
        replies: list[ReplyView] | Unset = UNSET
        if _replies is not UNSET:
            replies = []
            for replies_item_data in _replies:
                replies_item = ReplyView.from_dict(replies_item_data)

                replies.append(replies_item)

        reply_total = d.pop("replyTotal", UNSET)

        my_reply_post_view = cls(
            last_reply_at=last_reply_at,
            post=post,
            replies=replies,
            reply_total=reply_total,
        )

        my_reply_post_view.additional_properties = d
        return my_reply_post_view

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
