from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.fulfillment_history_view_event_type import FulfillmentHistoryViewEventType
from ..models.fulfillment_history_view_from_status import (
    FulfillmentHistoryViewFromStatus,
)
from ..models.fulfillment_history_view_to_status import FulfillmentHistoryViewToStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="FulfillmentHistoryView")


@_attrs_define
class FulfillmentHistoryView:
    """单次履约的状态流转记录

    Attributes:
        event_type (FulfillmentHistoryViewEventType):
        to_status (FulfillmentHistoryViewToStatus): 单次履约状态
        created_at (datetime.datetime | Unset):
        from_status (FulfillmentHistoryViewFromStatus | Unset): 首次接单时为空
        fulfillment_id (int | Unset):
        id (int | Unset):
        note (None | str | Unset):
        operator_id (int | Unset):
    """

    event_type: FulfillmentHistoryViewEventType
    to_status: FulfillmentHistoryViewToStatus
    created_at: datetime.datetime | Unset = UNSET
    from_status: FulfillmentHistoryViewFromStatus | Unset = UNSET
    fulfillment_id: int | Unset = UNSET
    id: int | Unset = UNSET
    note: None | str | Unset = UNSET
    operator_id: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        event_type = self.event_type.value

        to_status = self.to_status.value

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        from_status: str | Unset = UNSET
        if not isinstance(self.from_status, Unset):
            from_status = self.from_status.value

        fulfillment_id = self.fulfillment_id

        id = self.id

        note: None | str | Unset
        if isinstance(self.note, Unset):
            note = UNSET
        else:
            note = self.note

        operator_id = self.operator_id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "eventType": event_type,
                "toStatus": to_status,
            }
        )
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if from_status is not UNSET:
            field_dict["fromStatus"] = from_status
        if fulfillment_id is not UNSET:
            field_dict["fulfillmentId"] = fulfillment_id
        if id is not UNSET:
            field_dict["id"] = id
        if note is not UNSET:
            field_dict["note"] = note
        if operator_id is not UNSET:
            field_dict["operatorId"] = operator_id

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        event_type = FulfillmentHistoryViewEventType(d.pop("eventType"))

        to_status = FulfillmentHistoryViewToStatus(d.pop("toStatus"))

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        _from_status = d.pop("fromStatus", UNSET)
        from_status: FulfillmentHistoryViewFromStatus | Unset
        if isinstance(_from_status, Unset):
            from_status = UNSET
        else:
            from_status = FulfillmentHistoryViewFromStatus(_from_status)

        fulfillment_id = d.pop("fulfillmentId", UNSET)

        id = d.pop("id", UNSET)

        def _parse_note(data: object) -> None | str | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(None | str | Unset, data)

        note = _parse_note(d.pop("note", UNSET))

        operator_id = d.pop("operatorId", UNSET)

        fulfillment_history_view = cls(
            event_type=event_type,
            to_status=to_status,
            created_at=created_at,
            from_status=from_status,
            fulfillment_id=fulfillment_id,
            id=id,
            note=note,
            operator_id=operator_id,
        )

        fulfillment_history_view.additional_properties = d
        return fulfillment_history_view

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
