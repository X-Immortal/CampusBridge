from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.negotiation_expiry import NegotiationExpiry
from ..models.negotiation_view_status import NegotiationViewStatus

T = TypeVar("T", bound="NegotiationView")


@_attrs_define
class NegotiationView:
    """
    Attributes:
        created_at (datetime.datetime):
        expires_at (datetime.datetime):
        expiry_reason (NegotiationExpiry | None):
        handled_at (datetime.datetime | None):
        handler_id (None | UUID):
        id (UUID):
        initiator_id (UUID):
        reason (str):
        rejection_reason (None | str):
        status (NegotiationViewStatus):
    """

    created_at: datetime.datetime
    expires_at: datetime.datetime
    expiry_reason: NegotiationExpiry | None
    handled_at: datetime.datetime | None
    handler_id: None | UUID
    id: UUID
    initiator_id: UUID
    reason: str
    rejection_reason: None | str
    status: NegotiationViewStatus
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at = self.created_at.isoformat()

        expires_at = self.expires_at.isoformat()

        expiry_reason: None | str
        if isinstance(self.expiry_reason, NegotiationExpiry):
            expiry_reason = self.expiry_reason.value
        else:
            expiry_reason = self.expiry_reason

        handled_at: None | str
        if isinstance(self.handled_at, datetime.datetime):
            handled_at = self.handled_at.isoformat()
        else:
            handled_at = self.handled_at

        handler_id: None | str
        if isinstance(self.handler_id, UUID):
            handler_id = str(self.handler_id)
        else:
            handler_id = self.handler_id

        id = str(self.id)

        initiator_id = str(self.initiator_id)

        reason = self.reason

        rejection_reason: None | str
        rejection_reason = self.rejection_reason

        status = self.status.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "createdAt": created_at,
                "expiresAt": expires_at,
                "expiryReason": expiry_reason,
                "handledAt": handled_at,
                "handlerId": handler_id,
                "id": id,
                "initiatorId": initiator_id,
                "reason": reason,
                "rejectionReason": rejection_reason,
                "status": status,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        expires_at = datetime.datetime.fromisoformat(d.pop("expiresAt"))

        def _parse_expiry_reason(data: object) -> NegotiationExpiry | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                expiry_reason_type_0 = NegotiationExpiry(data)

                return expiry_reason_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(NegotiationExpiry | None, data)

        expiry_reason = _parse_expiry_reason(d.pop("expiryReason"))

        def _parse_handled_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                handled_at_type_0 = datetime.datetime.fromisoformat(data)

                return handled_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        handled_at = _parse_handled_at(d.pop("handledAt"))

        def _parse_handler_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                handler_id_type_0 = UUID(data)

                return handler_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        handler_id = _parse_handler_id(d.pop("handlerId"))

        id = UUID(d.pop("id"))

        initiator_id = UUID(d.pop("initiatorId"))

        reason = d.pop("reason")

        def _parse_rejection_reason(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        rejection_reason = _parse_rejection_reason(d.pop("rejectionReason"))

        status = NegotiationViewStatus(d.pop("status"))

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
