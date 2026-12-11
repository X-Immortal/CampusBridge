from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.post_interaction_view_target_type import PostInteractionViewTargetType
from ..models.post_interaction_view_type import PostInteractionViewType
from ..types import UNSET, Unset

T = TypeVar("T", bound="PostInteractionView")


@_attrs_define
class PostInteractionView:
    """
    Attributes:
        created_at (datetime.datetime | Unset):
        id (int | Unset):
        target_id (int | Unset):
        target_type (PostInteractionViewTargetType | Unset):
        type_ (PostInteractionViewType | Unset):
        user_id (int | Unset):
    """

    created_at: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    target_id: int | Unset = UNSET
    target_type: PostInteractionViewTargetType | Unset = UNSET
    type_: PostInteractionViewType | Unset = UNSET
    user_id: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        id = self.id

        target_id = self.target_id

        target_type: str | Unset = UNSET
        if not isinstance(self.target_type, Unset):
            target_type = self.target_type.value

        type_: str | Unset = UNSET
        if not isinstance(self.type_, Unset):
            type_ = self.type_.value

        user_id = self.user_id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if id is not UNSET:
            field_dict["id"] = id
        if target_id is not UNSET:
            field_dict["targetId"] = target_id
        if target_type is not UNSET:
            field_dict["targetType"] = target_type
        if type_ is not UNSET:
            field_dict["type"] = type_
        if user_id is not UNSET:
            field_dict["userId"] = user_id

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        id = d.pop("id", UNSET)

        target_id = d.pop("targetId", UNSET)

        _target_type = d.pop("targetType", UNSET)
        target_type: PostInteractionViewTargetType | Unset
        if isinstance(_target_type, Unset):
            target_type = UNSET
        else:
            target_type = PostInteractionViewTargetType(_target_type)

        _type_ = d.pop("type", UNSET)
        type_: PostInteractionViewType | Unset
        if isinstance(_type_, Unset):
            type_ = UNSET
        else:
            type_ = PostInteractionViewType(_type_)

        user_id = d.pop("userId", UNSET)

        post_interaction_view = cls(
            created_at=created_at,
            id=id,
            target_id=target_id,
            target_type=target_type,
            type_=type_,
            user_id=user_id,
        )

        post_interaction_view.additional_properties = d
        return post_interaction_view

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
