from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.negotiation_view_expiry_reason import NegotiationViewExpiryReason
from ..models.negotiation_view_status import NegotiationViewStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="NegotiationView")


@_attrs_define
class NegotiationView:
    """
    Attributes:
        created_at (datetime.datetime | Unset):
        expires_at (datetime.datetime | Unset):
        expiry_reason (NegotiationViewExpiryReason | Unset):
        handled_at (datetime.datetime | Unset):
        handler_id (int | Unset):
        id (int | Unset):
        initiator_id (int | Unset):
        reason (str | Unset):
        rejection_reason (str | Unset):
        status (NegotiationViewStatus | Unset):
    """

    created_at: datetime.datetime | Unset = UNSET
    expires_at: datetime.datetime | Unset = UNSET
    expiry_reason: NegotiationViewExpiryReason | Unset = UNSET
    handled_at: datetime.datetime | Unset = UNSET
    handler_id: int | Unset = UNSET
    id: int | Unset = UNSET
    initiator_id: int | Unset = UNSET
    reason: str | Unset = UNSET
    rejection_reason: str | Unset = UNSET
    status: NegotiationViewStatus | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        expires_at: str | Unset = UNSET
        if not isinstance(self.expires_at, Unset):
            expires_at = self.expires_at.isoformat()

        expiry_reason: str | Unset = UNSET
        if not isinstance(self.expiry_reason, Unset):
            expiry_reason = self.expiry_reason.value

        handled_at: str | Unset = UNSET
        if not isinstance(self.handled_at, Unset):
            handled_at = self.handled_at.isoformat()

        handler_id = self.handler_id

        id = self.id

        initiator_id = self.initiator_id

        reason = self.reason

        rejection_reason = self.rejection_reason

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if expires_at is not UNSET:
            field_dict["expiresAt"] = expires_at
        if expiry_reason is not UNSET:
            field_dict["expiryReason"] = expiry_reason
        if handled_at is not UNSET:
            field_dict["handledAt"] = handled_at
        if handler_id is not UNSET:
            field_dict["handlerId"] = handler_id
        if id is not UNSET:
            field_dict["id"] = id
        if initiator_id is not UNSET:
            field_dict["initiatorId"] = initiator_id
        if reason is not UNSET:
            field_dict["reason"] = reason
        if rejection_reason is not UNSET:
            field_dict["rejectionReason"] = rejection_reason
        if status is not UNSET:
            field_dict["status"] = status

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

        _expires_at = d.pop("expiresAt", UNSET)
        expires_at: datetime.datetime | Unset
        if isinstance(_expires_at, Unset):
            expires_at = UNSET
        else:
            expires_at = datetime.datetime.fromisoformat(_expires_at)

        _expiry_reason = d.pop("expiryReason", UNSET)
        expiry_reason: NegotiationViewExpiryReason | Unset
        if isinstance(_expiry_reason, Unset):
            expiry_reason = UNSET
        else:
            expiry_reason = NegotiationViewExpiryReason(_expiry_reason)

        _handled_at = d.pop("handledAt", UNSET)
        handled_at: datetime.datetime | Unset
        if isinstance(_handled_at, Unset):
            handled_at = UNSET
        else:
            handled_at = datetime.datetime.fromisoformat(_handled_at)

        handler_id = d.pop("handlerId", UNSET)

        id = d.pop("id", UNSET)

        initiator_id = d.pop("initiatorId", UNSET)

        reason = d.pop("reason", UNSET)

        rejection_reason = d.pop("rejectionReason", UNSET)

        _status = d.pop("status", UNSET)
        status: NegotiationViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = NegotiationViewStatus(_status)

        negotiation_view = cls(
            created_at=created_at,
            expires_at=expires_at,
            expiry_reason=expiry_reason,
            handled_at=handled_at,
            handler_id=handler_id,
            id=id,
            initiator_id=initiator_id,
            reason=reason,
            rejection_reason=rejection_reason,
            status=status,
        )

        negotiation_view.additional_properties = d
        return negotiation_view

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
