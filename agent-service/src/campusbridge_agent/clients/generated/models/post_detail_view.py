from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.file_view import FileView
    from ..models.post_view import PostView
    from ..models.reply_view import ReplyView


T = TypeVar("T", bound="PostDetailView")


@_attrs_define
class PostDetailView:
    """
    Attributes:
        images (list[FileView] | Unset):
        liked_by_current_user (bool | Unset):
        marked_by_current_user (bool | Unset):
        pinned_reply (ReplyView | Unset): 帖子回复
        pinned_reply_id (int | Unset):
        post (PostView | Unset): 帖子视图
    """

    images: list[FileView] | Unset = UNSET
    liked_by_current_user: bool | Unset = UNSET
    marked_by_current_user: bool | Unset = UNSET
    pinned_reply: ReplyView | Unset = UNSET
    pinned_reply_id: int | Unset = UNSET
    post: PostView | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        images: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.images, Unset):
            images = []
            for images_item_data in self.images:
                images_item = images_item_data.to_dict()
                images.append(images_item)

        liked_by_current_user = self.liked_by_current_user

        marked_by_current_user = self.marked_by_current_user

        pinned_reply: dict[str, Any] | Unset = UNSET
        if not isinstance(self.pinned_reply, Unset):
            pinned_reply = self.pinned_reply.to_dict()

        pinned_reply_id = self.pinned_reply_id

        post: dict[str, Any] | Unset = UNSET
        if not isinstance(self.post, Unset):
            post = self.post.to_dict()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if images is not UNSET:
            field_dict["images"] = images
        if liked_by_current_user is not UNSET:
            field_dict["likedByCurrentUser"] = liked_by_current_user
        if marked_by_current_user is not UNSET:
            field_dict["markedByCurrentUser"] = marked_by_current_user
        if pinned_reply is not UNSET:
            field_dict["pinnedReply"] = pinned_reply
        if pinned_reply_id is not UNSET:
            field_dict["pinnedReplyId"] = pinned_reply_id
        if post is not UNSET:
            field_dict["post"] = post

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.file_view import FileView
        from ..models.post_view import PostView
        from ..models.reply_view import ReplyView

        d = dict(src_dict)
        _images = d.pop("images", UNSET)
        images: list[FileView] | Unset = UNSET
        if _images is not UNSET:
            images = []
            for images_item_data in _images:
                images_item = FileView.from_dict(images_item_data)

                images.append(images_item)

        liked_by_current_user = d.pop("likedByCurrentUser", UNSET)

        marked_by_current_user = d.pop("markedByCurrentUser", UNSET)

        _pinned_reply = d.pop("pinnedReply", UNSET)
        pinned_reply: ReplyView | Unset
        if isinstance(_pinned_reply, Unset):
            pinned_reply = UNSET
        else:
            pinned_reply = ReplyView.from_dict(_pinned_reply)

        pinned_reply_id = d.pop("pinnedReplyId", UNSET)

        _post = d.pop("post", UNSET)
        post: PostView | Unset
        if isinstance(_post, Unset):
            post = UNSET
        else:
            post = PostView.from_dict(_post)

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
