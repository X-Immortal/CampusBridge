from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.notification_view_related_type import NotificationViewRelatedType
from ..models.notification_view_type import NotificationViewType
from ..types import UNSET, Unset

T = TypeVar("T", bound="NotificationView")


@_attrs_define
class NotificationView:
    """站内通知

    Attributes:
        content (str | Unset):
        created_at (datetime.datetime | Unset):
        id (int | Unset):
        read_at (datetime.datetime | None | Unset):
        related_id (int | Unset):
        related_type (NotificationViewRelatedType | Unset):
        title (str | Unset):
        type_ (NotificationViewType | Unset): 站内通知的业务类型
    """

    content: str | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    read_at: datetime.datetime | None | Unset = UNSET
    related_id: int | Unset = UNSET
    related_type: NotificationViewRelatedType | Unset = UNSET
    title: str | Unset = UNSET
    type_: NotificationViewType | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        content = self.content

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        id = self.id

        read_at: None | str | Unset
        if isinstance(self.read_at, Unset):
            read_at = UNSET
        elif isinstance(self.read_at, datetime.datetime):
            read_at = self.read_at.isoformat()
        else:
            read_at = self.read_at

        related_id = self.related_id

        related_type: str | Unset = UNSET
        if not isinstance(self.related_type, Unset):
            related_type = self.related_type.value

        title = self.title

        type_: str | Unset = UNSET
        if not isinstance(self.type_, Unset):
            type_ = self.type_.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if content is not UNSET:
            field_dict["content"] = content
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if id is not UNSET:
            field_dict["id"] = id
        if read_at is not UNSET:
            field_dict["readAt"] = read_at
        if related_id is not UNSET:
            field_dict["relatedId"] = related_id
        if related_type is not UNSET:
            field_dict["relatedType"] = related_type
        if title is not UNSET:
            field_dict["title"] = title
        if type_ is not UNSET:
            field_dict["type"] = type_

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        content = d.pop("content", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        id = d.pop("id", UNSET)

        def _parse_read_at(data: object) -> datetime.datetime | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                read_at_type_0 = datetime.datetime.fromisoformat(data)

                return read_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None | Unset, data)

        read_at = _parse_read_at(d.pop("readAt", UNSET))

        related_id = d.pop("relatedId", UNSET)

        _related_type = d.pop("relatedType", UNSET)
        related_type: NotificationViewRelatedType | Unset
        if isinstance(_related_type, Unset):
            related_type = UNSET
        else:
            related_type = NotificationViewRelatedType(_related_type)

        title = d.pop("title", UNSET)

        _type_ = d.pop("type", UNSET)
        type_: NotificationViewType | Unset
        if isinstance(_type_, Unset):
            type_ = UNSET
        else:
            type_ = NotificationViewType(_type_)

        notification_view = cls(
            content=content,
            created_at=created_at,
            id=id,
            read_at=read_at,
            related_id=related_id,
            related_type=related_type,
            title=title,
            type_=type_,
        )

        notification_view.additional_properties = d
        return notification_view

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
