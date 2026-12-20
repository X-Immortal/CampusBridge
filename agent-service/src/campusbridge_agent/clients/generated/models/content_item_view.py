from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.content_item_view_campus import ContentItemViewCampus
from ..models.content_item_view_category import ContentItemViewCategory
from ..models.content_item_view_item_type import ContentItemViewItemType
from ..models.content_item_view_matching_mode import ContentItemViewMatchingMode
from ..models.content_item_view_reward_type import ContentItemViewRewardType
from ..models.content_item_view_status import ContentItemViewStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="ContentItemView")


@_attrs_define
class ContentItemView:
    """公开帖子或招募任务的摘要

    Attributes:
        tags (list[str]):
        author_avatar_url (str | Unset): 作者头像地址，未设置头像时为空
        author_id (int | Unset):
        author_name (str | Unset):
        campus (ContentItemViewCampus | Unset): 任务所在校区，仅任务条目返回
        category (ContentItemViewCategory | Unset): 任务品类，仅任务条目返回
        created_at (datetime.datetime | Unset):
        deadline (datetime.datetime | Unset): 任务截止时间，仅任务条目返回
        delivery_location (str | Unset):
        image_count (int | Unset): 帖子配图数量
        images (list[str] | Unset): 帖子配图地址，按发布顺序；任务条目为空
        item_type (ContentItemViewItemType | Unset):
        like_count (int | Unset):
        location (str | Unset): 任务地点，仅任务条目返回
        mark_count (int | Unset): 帖子收藏总数，任务条目为 0
        matching_mode (ContentItemViewMatchingMode | Unset): 接单模式
        reply_count (int | Unset):
        reward_amount (int | Unset): 线上支付报酬金额（元）
        reward_description (str | Unset):
        reward_type (ContentItemViewRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        sort_time (datetime.datetime | Unset):
        source_id (int | Unset):
        status (ContentItemViewStatus | Unset): 公开内容流中的帖子与任务状态
        summary (str | Unset):
        title (str | Unset):
        viewer_follows_author (bool | Unset): 当前请求用户是否已关注作者，未登录时为 false
        viewer_liked (bool | Unset): 当前请求用户是否已点赞
        viewer_marked (bool | Unset): 当前请求用户是否已收藏
    """

    tags: list[str]
    author_avatar_url: str | Unset = UNSET
    author_id: int | Unset = UNSET
    author_name: str | Unset = UNSET
    campus: ContentItemViewCampus | Unset = UNSET
    category: ContentItemViewCategory | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    deadline: datetime.datetime | Unset = UNSET
    delivery_location: str | Unset = UNSET
    image_count: int | Unset = UNSET
    images: list[str] | Unset = UNSET
    item_type: ContentItemViewItemType | Unset = UNSET
    like_count: int | Unset = UNSET
    location: str | Unset = UNSET
    mark_count: int | Unset = UNSET
    matching_mode: ContentItemViewMatchingMode | Unset = UNSET
    reply_count: int | Unset = UNSET
    reward_amount: int | Unset = UNSET
    reward_description: str | Unset = UNSET
    reward_type: ContentItemViewRewardType | Unset = UNSET
    sort_time: datetime.datetime | Unset = UNSET
    source_id: int | Unset = UNSET
    status: ContentItemViewStatus | Unset = UNSET
    summary: str | Unset = UNSET
    title: str | Unset = UNSET
    viewer_follows_author: bool | Unset = UNSET
    viewer_liked: bool | Unset = UNSET
    viewer_marked: bool | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        tags = self.tags

        author_avatar_url = self.author_avatar_url

        author_id = self.author_id

        author_name = self.author_name

        campus: str | Unset = UNSET
        if not isinstance(self.campus, Unset):
            campus = self.campus.value

        category: str | Unset = UNSET
        if not isinstance(self.category, Unset):
            category = self.category.value

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        deadline: str | Unset = UNSET
        if not isinstance(self.deadline, Unset):
            deadline = self.deadline.isoformat()

        delivery_location = self.delivery_location

        image_count = self.image_count

        images: list[str] | Unset = UNSET
        if not isinstance(self.images, Unset):
            images = self.images

        item_type: str | Unset = UNSET
        if not isinstance(self.item_type, Unset):
            item_type = self.item_type.value

        like_count = self.like_count

        location = self.location

        mark_count = self.mark_count

        matching_mode: str | Unset = UNSET
        if not isinstance(self.matching_mode, Unset):
            matching_mode = self.matching_mode.value

        reply_count = self.reply_count

        reward_amount = self.reward_amount

        reward_description = self.reward_description

        reward_type: str | Unset = UNSET
        if not isinstance(self.reward_type, Unset):
            reward_type = self.reward_type.value

        sort_time: str | Unset = UNSET
        if not isinstance(self.sort_time, Unset):
            sort_time = self.sort_time.isoformat()

        source_id = self.source_id

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        summary = self.summary

        title = self.title

        viewer_follows_author = self.viewer_follows_author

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
        if campus is not UNSET:
            field_dict["campus"] = campus
        if category is not UNSET:
            field_dict["category"] = category
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if deadline is not UNSET:
            field_dict["deadline"] = deadline
        if delivery_location is not UNSET:
            field_dict["deliveryLocation"] = delivery_location
        if image_count is not UNSET:
            field_dict["imageCount"] = image_count
        if images is not UNSET:
            field_dict["images"] = images
        if item_type is not UNSET:
            field_dict["itemType"] = item_type
        if like_count is not UNSET:
            field_dict["likeCount"] = like_count
        if location is not UNSET:
            field_dict["location"] = location
        if mark_count is not UNSET:
            field_dict["markCount"] = mark_count
        if matching_mode is not UNSET:
            field_dict["matchingMode"] = matching_mode
        if reply_count is not UNSET:
            field_dict["replyCount"] = reply_count
        if reward_amount is not UNSET:
            field_dict["rewardAmount"] = reward_amount
        if reward_description is not UNSET:
            field_dict["rewardDescription"] = reward_description
        if reward_type is not UNSET:
            field_dict["rewardType"] = reward_type
        if sort_time is not UNSET:
            field_dict["sortTime"] = sort_time
        if source_id is not UNSET:
            field_dict["sourceId"] = source_id
        if status is not UNSET:
            field_dict["status"] = status
        if summary is not UNSET:
            field_dict["summary"] = summary
        if title is not UNSET:
            field_dict["title"] = title
        if viewer_follows_author is not UNSET:
            field_dict["viewerFollowsAuthor"] = viewer_follows_author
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

        _campus = d.pop("campus", UNSET)
        campus: ContentItemViewCampus | Unset
        if isinstance(_campus, Unset):
            campus = UNSET
        else:
            campus = ContentItemViewCampus(_campus)

        _category = d.pop("category", UNSET)
        category: ContentItemViewCategory | Unset
        if isinstance(_category, Unset):
            category = UNSET
        else:
            category = ContentItemViewCategory(_category)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        _deadline = d.pop("deadline", UNSET)
        deadline: datetime.datetime | Unset
        if isinstance(_deadline, Unset):
            deadline = UNSET
        else:
            deadline = datetime.datetime.fromisoformat(_deadline)

        delivery_location = d.pop("deliveryLocation", UNSET)

        image_count = d.pop("imageCount", UNSET)

        images = cast(list[str], d.pop("images", UNSET))

        _item_type = d.pop("itemType", UNSET)
        item_type: ContentItemViewItemType | Unset
        if isinstance(_item_type, Unset):
            item_type = UNSET
        else:
            item_type = ContentItemViewItemType(_item_type)

        like_count = d.pop("likeCount", UNSET)

        location = d.pop("location", UNSET)

        mark_count = d.pop("markCount", UNSET)

        _matching_mode = d.pop("matchingMode", UNSET)
        matching_mode: ContentItemViewMatchingMode | Unset
        if isinstance(_matching_mode, Unset):
            matching_mode = UNSET
        else:
            matching_mode = ContentItemViewMatchingMode(_matching_mode)

        reply_count = d.pop("replyCount", UNSET)

        reward_amount = d.pop("rewardAmount", UNSET)

        reward_description = d.pop("rewardDescription", UNSET)

        _reward_type = d.pop("rewardType", UNSET)
        reward_type: ContentItemViewRewardType | Unset
        if isinstance(_reward_type, Unset):
            reward_type = UNSET
        else:
            reward_type = ContentItemViewRewardType(_reward_type)

        _sort_time = d.pop("sortTime", UNSET)
        sort_time: datetime.datetime | Unset
        if isinstance(_sort_time, Unset):
            sort_time = UNSET
        else:
            sort_time = datetime.datetime.fromisoformat(_sort_time)

        source_id = d.pop("sourceId", UNSET)

        _status = d.pop("status", UNSET)
        status: ContentItemViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = ContentItemViewStatus(_status)

        summary = d.pop("summary", UNSET)

        title = d.pop("title", UNSET)

        viewer_follows_author = d.pop("viewerFollowsAuthor", UNSET)

        viewer_liked = d.pop("viewerLiked", UNSET)

        viewer_marked = d.pop("viewerMarked", UNSET)

        content_item_view = cls(
            tags=tags,
            author_avatar_url=author_avatar_url,
            author_id=author_id,
            author_name=author_name,
            campus=campus,
            category=category,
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
            title=title,
            viewer_follows_author=viewer_follows_author,
            viewer_liked=viewer_liked,
            viewer_marked=viewer_marked,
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
