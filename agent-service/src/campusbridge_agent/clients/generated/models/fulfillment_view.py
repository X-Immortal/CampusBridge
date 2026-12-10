from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.fulfillment_view_status import FulfillmentViewStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="FulfillmentView")


@_attrs_define
class FulfillmentView:
    """
    Attributes:
        accepted_at (datetime.datetime | Unset):
        id (int | Unset):
        provider_id (int | Unset):
        status (FulfillmentViewStatus | Unset): 单次履约状态
    """

    accepted_at: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    provider_id: int | Unset = UNSET
    status: FulfillmentViewStatus | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        accepted_at: str | Unset = UNSET
        if not isinstance(self.accepted_at, Unset):
            accepted_at = self.accepted_at.isoformat()

        id = self.id

        provider_id = self.provider_id

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if accepted_at is not UNSET:
            field_dict["acceptedAt"] = accepted_at
        if id is not UNSET:
            field_dict["id"] = id
        if provider_id is not UNSET:
            field_dict["providerId"] = provider_id
        if status is not UNSET:
            field_dict["status"] = status

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        _accepted_at = d.pop("acceptedAt", UNSET)
        accepted_at: datetime.datetime | Unset
        if isinstance(_accepted_at, Unset):
            accepted_at = UNSET
        else:
            accepted_at = datetime.datetime.fromisoformat(_accepted_at)

        id = d.pop("id", UNSET)

        provider_id = d.pop("providerId", UNSET)

        _status = d.pop("status", UNSET)
        status: FulfillmentViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = FulfillmentViewStatus(_status)

        fulfillment_view = cls(
            accepted_at=accepted_at,
            id=id,
            provider_id=provider_id,
            status=status,
        )

        fulfillment_view.additional_properties = d
        return fulfillment_view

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
