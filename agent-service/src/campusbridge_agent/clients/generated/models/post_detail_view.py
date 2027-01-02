from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

if TYPE_CHECKING:
    from ..models.file_view import FileView
    from ..models.post_view import PostView
    from ..models.reply_view import ReplyView


T = TypeVar("T", bound="PostDetailView")


@_attrs_define
class PostDetailView:
    """
    Attributes:
        images (list[FileView]):
        liked_by_current_user (bool):
        marked_by_current_user (bool):
        pinned_reply (None | ReplyView):
        pinned_reply_id (None | UUID):
        post (PostView): 帖子视图
    """

    images: list[FileView]
    liked_by_current_user: bool
    marked_by_current_user: bool
    pinned_reply: None | ReplyView
    pinned_reply_id: None | UUID
    post: PostView
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        from ..models.reply_view import ReplyView

        images = []
        for images_item_data in self.images:
            images_item = images_item_data.to_dict()
            images.append(images_item)

        liked_by_current_user = self.liked_by_current_user

        marked_by_current_user = self.marked_by_current_user

        pinned_reply: dict[str, Any] | None
        if isinstance(self.pinned_reply, ReplyView):
            pinned_reply = self.pinned_reply.to_dict()
        else:
            pinned_reply = self.pinned_reply

        pinned_reply_id: None | str
        if isinstance(self.pinned_reply_id, UUID):
            pinned_reply_id = str(self.pinned_reply_id)
        else:
            pinned_reply_id = self.pinned_reply_id

        post = self.post.to_dict()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "images": images,
                "likedByCurrentUser": liked_by_current_user,
                "markedByCurrentUser": marked_by_current_user,
                "pinnedReply": pinned_reply,
                "pinnedReplyId": pinned_reply_id,
                "post": post,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.file_view import FileView
        from ..models.post_view import PostView
        from ..models.reply_view import ReplyView

        d = dict(src_dict)
        images = []
        _images = d.pop("images")
        for images_item_data in _images:
            images_item = FileView.from_dict(images_item_data)

            images.append(images_item)

        liked_by_current_user = d.pop("likedByCurrentUser")

        marked_by_current_user = d.pop("markedByCurrentUser")

        def _parse_pinned_reply(data: object) -> None | ReplyView:
            if data is None:
                return data
            try:
                if not isinstance(data, dict):
                    raise TypeError()
                pinned_reply_type_0 = ReplyView.from_dict(data)

                return pinned_reply_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | ReplyView, data)

        pinned_reply = _parse_pinned_reply(d.pop("pinnedReply"))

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

        post = PostView.from_dict(d.pop("post"))

        post_detail_view = cls(
            images=images,
            liked_by_current_user=liked_by_current_user,
            marked_by_current_user=marked_by_current_user,
            pinned_reply=pinned_reply,
            pinned_reply_id=pinned_reply_id,
            post=post,
        )

        post_detail_view.additional_properties = d
        return post_detail_view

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
