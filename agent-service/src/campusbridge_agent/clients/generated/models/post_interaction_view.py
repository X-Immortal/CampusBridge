from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.post_interaction_view_target_type import PostInteractionViewTargetType
from ..models.post_interaction_view_type import PostInteractionViewType

T = TypeVar("T", bound="PostInteractionView")


@_attrs_define
class PostInteractionView:
    """
    Attributes:
        created_at (datetime.datetime):
        id (UUID):
        target_id (UUID):
        target_type (PostInteractionViewTargetType):
        type_ (PostInteractionViewType):
        user_id (UUID):
    """

    created_at: datetime.datetime
    id: UUID
    target_id: UUID
    target_type: PostInteractionViewTargetType
    type_: PostInteractionViewType
    user_id: UUID
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at = self.created_at.isoformat()

        id = str(self.id)

        target_id = str(self.target_id)

        target_type = self.target_type.value

        type_ = self.type_.value

        user_id = str(self.user_id)

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "createdAt": created_at,
                "id": id,
                "targetId": target_id,
                "targetType": target_type,
                "type": type_,
                "userId": user_id,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        id = UUID(d.pop("id"))

        target_id = UUID(d.pop("targetId"))

        target_type = PostInteractionViewTargetType(d.pop("targetType"))

        type_ = PostInteractionViewType(d.pop("type"))

        user_id = UUID(d.pop("userId"))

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
