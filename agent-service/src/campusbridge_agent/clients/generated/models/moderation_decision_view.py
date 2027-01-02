from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.moderation_decision_view_action import ModerationDecisionViewAction
from ..models.moderation_decision_view_target_type import (
    ModerationDecisionViewTargetType,
)
from ..models.severity import Severity

T = TypeVar("T", bound="ModerationDecisionView")


@_attrs_define
class ModerationDecisionView:
    """
    Attributes:
        account_disabled (bool):
        action (ModerationDecisionViewAction):
        decision_note (str):
        handled_at (datetime.datetime):
        handler_id (UUID):
        id (UUID):
        severity (None | Severity):
        target_id (UUID):
        target_type (ModerationDecisionViewTargetType):
        target_user_id (None | UUID):
    """

    account_disabled: bool
    action: ModerationDecisionViewAction
    decision_note: str
    handled_at: datetime.datetime
    handler_id: UUID
    id: UUID
    severity: None | Severity
    target_id: UUID
    target_type: ModerationDecisionViewTargetType
    target_user_id: None | UUID
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        account_disabled = self.account_disabled

        action = self.action.value

        decision_note = self.decision_note

        handled_at = self.handled_at.isoformat()

        handler_id = str(self.handler_id)

        id = str(self.id)

        severity: None | str
        if isinstance(self.severity, Severity):
            severity = self.severity.value
        else:
            severity = self.severity

        target_id = str(self.target_id)

        target_type = self.target_type.value

        target_user_id: None | str
        if isinstance(self.target_user_id, UUID):
            target_user_id = str(self.target_user_id)
        else:
            target_user_id = self.target_user_id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "accountDisabled": account_disabled,
                "action": action,
                "decisionNote": decision_note,
                "handledAt": handled_at,
                "handlerId": handler_id,
                "id": id,
                "severity": severity,
                "targetId": target_id,
                "targetType": target_type,
                "targetUserId": target_user_id,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        account_disabled = d.pop("accountDisabled")

        action = ModerationDecisionViewAction(d.pop("action"))

        decision_note = d.pop("decisionNote")

        handled_at = datetime.datetime.fromisoformat(d.pop("handledAt"))

        handler_id = UUID(d.pop("handlerId"))

        id = UUID(d.pop("id"))

        def _parse_severity(data: object) -> None | Severity:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                severity_type_0 = Severity(data)

                return severity_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | Severity, data)

        severity = _parse_severity(d.pop("severity"))

        target_id = UUID(d.pop("targetId"))

        target_type = ModerationDecisionViewTargetType(d.pop("targetType"))

        def _parse_target_user_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                target_user_id_type_0 = UUID(data)

                return target_user_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        target_user_id = _parse_target_user_id(d.pop("targetUserId"))

        moderation_decision_view = cls(
            account_disabled=account_disabled,
            action=action,
            decision_note=decision_note,
            handled_at=handled_at,
            handler_id=handler_id,
            id=id,
            severity=severity,
            target_id=target_id,
            target_type=target_type,
            target_user_id=target_user_id,
        )

        moderation_decision_view.additional_properties = d
        return moderation_decision_view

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
