from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.campus import Campus
from ..models.content_item_view_category import ContentItemViewCategory
from ..models.content_item_view_item_type import ContentItemViewItemType
from ..models.content_item_view_status import ContentItemViewStatus
from ..models.matching_mode import MatchingMode
from ..models.reward_type import RewardType
from ..types import UNSET, Unset

T = TypeVar("T", bound="ContentItemView")


@_attrs_define
class ContentItemView:
    """公开帖子或招募任务的摘要

    Attributes:
        author_avatar_url (None | str): 作者头像地址，未设置时为 null
        author_id (UUID):
        author_name (None | str):
        campus (Campus | None): 任务所在校区，帖子条目为 null
        created_at (datetime.datetime):
        deadline (datetime.datetime | None): 任务截止时间，帖子条目为 null
        delivery_location (None | str):
        image_count (int): 帖子配图数量
        images (list[str]): 帖子配图地址，按发布顺序；任务条目为空
        item_type (ContentItemViewItemType):
        like_count (int):
        location (None | str): 任务地点，帖子条目为 null
        mark_count (int): 帖子收藏总数，任务条目为 0
        matching_mode (MatchingMode | None):
        reply_count (int):
        reward_amount (int | None): 线上支付报酬金额（元）
        reward_description (None | str):
        reward_type (None | RewardType):
        sort_time (datetime.datetime | None):
        source_id (UUID):
        status (ContentItemViewStatus): 公开内容流中的帖子与任务状态
        summary (str):
        tags (list[str]):
        title (str):
        viewer_follows_author (bool): 当前请求用户是否已关注作者，未登录时为 false
        viewer_liked (bool): 当前请求用户是否已点赞
        viewer_marked (bool): 当前请求用户是否已收藏
        category (ContentItemViewCategory | Unset): 任务品类，仅任务条目返回
    """

    author_avatar_url: None | str
    author_id: UUID
    author_name: None | str
    campus: Campus | None
    created_at: datetime.datetime
    deadline: datetime.datetime | None
    delivery_location: None | str
    image_count: int
    images: list[str]
    item_type: ContentItemViewItemType
    like_count: int
    location: None | str
    mark_count: int
    matching_mode: MatchingMode | None
    reply_count: int
    reward_amount: int | None
    reward_description: None | str
    reward_type: None | RewardType
    sort_time: datetime.datetime | None
    source_id: UUID
    status: ContentItemViewStatus
    summary: str
    tags: list[str]
    title: str
    viewer_follows_author: bool
    viewer_liked: bool
    viewer_marked: bool
    category: ContentItemViewCategory | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        author_avatar_url: None | str
        author_avatar_url = self.author_avatar_url

        author_id = str(self.author_id)

        author_name: None | str
        author_name = self.author_name

        campus: None | str
        if isinstance(self.campus, Campus):
            campus = self.campus.value
        else:
            campus = self.campus

        created_at = self.created_at.isoformat()

        deadline: None | str
        if isinstance(self.deadline, datetime.datetime):
            deadline = self.deadline.isoformat()
        else:
            deadline = self.deadline

        delivery_location: None | str
        delivery_location = self.delivery_location

        image_count = self.image_count

        images = self.images

        item_type = self.item_type.value

        like_count = self.like_count

        location: None | str
        location = self.location

        mark_count = self.mark_count

        matching_mode: None | str
        if isinstance(self.matching_mode, MatchingMode):
            matching_mode = self.matching_mode.value
        else:
            matching_mode = self.matching_mode

        reply_count = self.reply_count

        reward_amount: int | None
        reward_amount = self.reward_amount

        reward_description: None | str
        reward_description = self.reward_description

        reward_type: None | str
        if isinstance(self.reward_type, RewardType):
            reward_type = self.reward_type.value
        else:
            reward_type = self.reward_type

        sort_time: None | str
        if isinstance(self.sort_time, datetime.datetime):
            sort_time = self.sort_time.isoformat()
        else:
            sort_time = self.sort_time

        source_id = str(self.source_id)

        status = self.status.value

        summary = self.summary

        tags = self.tags

        title = self.title

        viewer_follows_author = self.viewer_follows_author

        viewer_liked = self.viewer_liked

        viewer_marked = self.viewer_marked

        category: str | Unset = UNSET
        if not isinstance(self.category, Unset):
            category = self.category.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "authorAvatarUrl": author_avatar_url,
                "authorId": author_id,
                "authorName": author_name,
                "campus": campus,
                "createdAt": created_at,
                "deadline": deadline,
                "deliveryLocation": delivery_location,
                "imageCount": image_count,
                "images": images,
                "itemType": item_type,
                "likeCount": like_count,
                "location": location,
                "markCount": mark_count,
                "matchingMode": matching_mode,
                "replyCount": reply_count,
                "rewardAmount": reward_amount,
                "rewardDescription": reward_description,
                "rewardType": reward_type,
                "sortTime": sort_time,
                "sourceId": source_id,
                "status": status,
                "summary": summary,
                "tags": tags,
                "title": title,
                "viewerFollowsAuthor": viewer_follows_author,
                "viewerLiked": viewer_liked,
                "viewerMarked": viewer_marked,
            }
        )
        if category is not UNSET:
            field_dict["category"] = category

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

        def _parse_campus(data: object) -> Campus | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                campus_type_0 = Campus(data)

                return campus_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(Campus | None, data)

        campus = _parse_campus(d.pop("campus"))

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        def _parse_deadline(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                deadline_type_0 = datetime.datetime.fromisoformat(data)

                return deadline_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        deadline = _parse_deadline(d.pop("deadline"))

        def _parse_delivery_location(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        delivery_location = _parse_delivery_location(d.pop("deliveryLocation"))

        image_count = d.pop("imageCount")

        images = cast(list[str], d.pop("images"))

        item_type = ContentItemViewItemType(d.pop("itemType"))

        like_count = d.pop("likeCount")

        def _parse_location(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        location = _parse_location(d.pop("location"))

        mark_count = d.pop("markCount")

        def _parse_matching_mode(data: object) -> MatchingMode | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                matching_mode_type_0 = MatchingMode(data)

                return matching_mode_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(MatchingMode | None, data)

        matching_mode = _parse_matching_mode(d.pop("matchingMode"))

        reply_count = d.pop("replyCount")

        def _parse_reward_amount(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        reward_amount = _parse_reward_amount(d.pop("rewardAmount"))

        def _parse_reward_description(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        reward_description = _parse_reward_description(d.pop("rewardDescription"))

        def _parse_reward_type(data: object) -> None | RewardType:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                reward_type_type_0 = RewardType(data)

                return reward_type_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | RewardType, data)

        reward_type = _parse_reward_type(d.pop("rewardType"))

        def _parse_sort_time(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                sort_time_type_0 = datetime.datetime.fromisoformat(data)

                return sort_time_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        sort_time = _parse_sort_time(d.pop("sortTime"))

        source_id = UUID(d.pop("sourceId"))

        status = ContentItemViewStatus(d.pop("status"))

        summary = d.pop("summary")

        tags = cast(list[str], d.pop("tags"))

        title = d.pop("title")

        viewer_follows_author = d.pop("viewerFollowsAuthor")

        viewer_liked = d.pop("viewerLiked")

        viewer_marked = d.pop("viewerMarked")

        _category = d.pop("category", UNSET)
        category: ContentItemViewCategory | Unset
        if isinstance(_category, Unset):
            category = UNSET
        else:
            category = ContentItemViewCategory(_category)

        content_item_view = cls(
            author_avatar_url=author_avatar_url,
            author_id=author_id,
            author_name=author_name,
            campus=campus,
            created_at=created_at,
            deadline=deadline,
            delivery_location=delivery_location,
            image_count=image_count,
            images=images,
            item_type=item_type,
            like_count=like_count,
            location=location,
            mark_count=mark_count,
            matching_mode=matching_mode,
            reply_count=reply_count,
            reward_amount=reward_amount,
            reward_description=reward_description,
            reward_type=reward_type,
            sort_time=sort_time,
            source_id=source_id,
            status=status,
            summary=summary,
            tags=tags,
            title=title,
            viewer_follows_author=viewer_follows_author,
            viewer_liked=viewer_liked,
            viewer_marked=viewer_marked,
            category=category,
        )

        content_item_view.additional_properties = d
        return content_item_view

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
