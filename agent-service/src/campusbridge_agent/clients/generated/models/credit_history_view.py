from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.credit_history_view_source_type import CreditHistoryViewSourceType
from ..types import UNSET, Unset

T = TypeVar("T", bound="CreditHistoryView")


@_attrs_define
class CreditHistoryView:
    """
    Attributes:
        change_value (int | Unset):
        created_at (datetime.datetime | Unset):
        fulfillment_id (int | Unset):
        id (int | Unset):
        reason (str | Unset):
        score_after (int | Unset):
        source_id (int | Unset):
        source_type (CreditHistoryViewSourceType | Unset):
    """

    change_value: int | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    fulfillment_id: int | Unset = UNSET
    id: int | Unset = UNSET
    reason: str | Unset = UNSET
    score_after: int | Unset = UNSET
    source_id: int | Unset = UNSET
    source_type: CreditHistoryViewSourceType | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        change_value = self.change_value

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        fulfillment_id = self.fulfillment_id

        id = self.id

        reason = self.reason

        score_after = self.score_after

        source_id = self.source_id

        source_type: str | Unset = UNSET
        if not isinstance(self.source_type, Unset):
            source_type = self.source_type.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if change_value is not UNSET:
            field_dict["changeValue"] = change_value
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if fulfillment_id is not UNSET:
            field_dict["fulfillmentId"] = fulfillment_id
        if id is not UNSET:
            field_dict["id"] = id
        if reason is not UNSET:
            field_dict["reason"] = reason
        if score_after is not UNSET:
            field_dict["scoreAfter"] = score_after
        if source_id is not UNSET:
            field_dict["sourceId"] = source_id
        if source_type is not UNSET:
            field_dict["sourceType"] = source_type

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        change_value = d.pop("changeValue", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        fulfillment_id = d.pop("fulfillmentId", UNSET)

        id = d.pop("id", UNSET)

        reason = d.pop("reason", UNSET)

        score_after = d.pop("scoreAfter", UNSET)

        source_id = d.pop("sourceId", UNSET)

        _source_type = d.pop("sourceType", UNSET)
        source_type: CreditHistoryViewSourceType | Unset
        if isinstance(_source_type, Unset):
            source_type = UNSET
        else:
            source_type = CreditHistoryViewSourceType(_source_type)

        credit_history_view = cls(
            change_value=change_value,
            created_at=created_at,
            fulfillment_id=fulfillment_id,
            id=id,
            reason=reason,
            score_after=score_after,
            source_id=source_id,
            source_type=source_type,
        )

        credit_history_view.additional_properties = d
        return credit_history_view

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
