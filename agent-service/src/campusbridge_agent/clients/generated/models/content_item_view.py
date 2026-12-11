from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.content_item_view_item_type import ContentItemViewItemType
from ..models.content_item_view_reward_type import ContentItemViewRewardType
from ..types import UNSET, Unset

T = TypeVar("T", bound="ContentItemView")


@_attrs_define
class ContentItemView:
    """公开帖子或招募任务的摘要

    Attributes:
        tags (list[str]):
        author_id (int | Unset):
        author_name (str | Unset):
        category (str | Unset): 任务品类，仅任务条目返回
        created_at (datetime.datetime | Unset):
        item_type (ContentItemViewItemType | Unset):
        reward_amount (int | Unset): 线上支付报酬金额（元）
        reward_description (str | Unset):
        reward_type (ContentItemViewRewardType | Unset): 任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）
        sort_time (datetime.datetime | Unset):
        source_id (int | Unset):
        status (str | Unset):
        summary (str | Unset):
        title (str | Unset):
    """

    tags: list[str]
    author_id: int | Unset = UNSET
    author_name: str | Unset = UNSET
    category: str | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    item_type: ContentItemViewItemType | Unset = UNSET
    reward_amount: int | Unset = UNSET
    reward_description: str | Unset = UNSET
    reward_type: ContentItemViewRewardType | Unset = UNSET
    sort_time: datetime.datetime | Unset = UNSET
    source_id: int | Unset = UNSET
    status: str | Unset = UNSET
    summary: str | Unset = UNSET
    title: str | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        tags = self.tags

        author_id = self.author_id

        author_name = self.author_name

        category = self.category

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        item_type: str | Unset = UNSET
        if not isinstance(self.item_type, Unset):
            item_type = self.item_type.value

        reward_amount = self.reward_amount

        reward_description = self.reward_description

        reward_type: str | Unset = UNSET
        if not isinstance(self.reward_type, Unset):
            reward_type = self.reward_type.value

        sort_time: str | Unset = UNSET
        if not isinstance(self.sort_time, Unset):
            sort_time = self.sort_time.isoformat()

        source_id = self.source_id

        status = self.status

        summary = self.summary

        title = self.title

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "tags": tags,
            }
        )
        if author_id is not UNSET:
            field_dict["authorId"] = author_id
        if author_name is not UNSET:
            field_dict["authorName"] = author_name
        if category is not UNSET:
            field_dict["category"] = category
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if item_type is not UNSET:
            field_dict["itemType"] = item_type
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

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        tags = cast(list[str], d.pop("tags"))

        author_id = d.pop("authorId", UNSET)

        author_name = d.pop("authorName", UNSET)

        category = d.pop("category", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        _item_type = d.pop("itemType", UNSET)
        item_type: ContentItemViewItemType | Unset
        if isinstance(_item_type, Unset):
            item_type = UNSET
        else:
            item_type = ContentItemViewItemType(_item_type)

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

        status = d.pop("status", UNSET)

        summary = d.pop("summary", UNSET)

        title = d.pop("title", UNSET)

        content_item_view = cls(
            tags=tags,
            author_id=author_id,
            author_name=author_name,
            category=category,
            created_at=created_at,
            item_type=item_type,
            reward_amount=reward_amount,
            reward_description=reward_description,
            reward_type=reward_type,
            sort_time=sort_time,
            source_id=source_id,
            status=status,
            summary=summary,
            title=title,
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
