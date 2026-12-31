from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

if TYPE_CHECKING:
    from ..models.post_view import PostView
    from ..models.reply_view import ReplyView


T = TypeVar("T", bound="MyReplyPostView")


@_attrs_define
class MyReplyPostView:
    """
    Attributes:
        last_reply_at (datetime.datetime):
        post (PostView): 帖子视图
        replies (list[ReplyView]):
        reply_total (int):
    """

    last_reply_at: datetime.datetime
    post: PostView
    replies: list[ReplyView]
    reply_total: int
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        last_reply_at = self.last_reply_at.isoformat()

        post = self.post.to_dict()

        replies = []
        for replies_item_data in self.replies:
            replies_item = replies_item_data.to_dict()
            replies.append(replies_item)

        reply_total = self.reply_total

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "lastReplyAt": last_reply_at,
                "post": post,
                "replies": replies,
                "replyTotal": reply_total,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.post_view import PostView
        from ..models.reply_view import ReplyView

        d = dict(src_dict)
        last_reply_at = datetime.datetime.fromisoformat(d.pop("lastReplyAt"))

        post = PostView.from_dict(d.pop("post"))

        replies = []
        _replies = d.pop("replies")
        for replies_item_data in _replies:
            replies_item = ReplyView.from_dict(replies_item_data)

            replies.append(replies_item)

        reply_total = d.pop("replyTotal")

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
