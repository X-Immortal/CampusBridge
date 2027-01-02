from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.report_decision_view_action import ReportDecisionViewAction
from ..models.report_decision_view_target_type import ReportDecisionViewTargetType
from ..models.severity import Severity

T = TypeVar("T", bound="ReportDecisionView")


@_attrs_define
class ReportDecisionView:
    """
    Attributes:
        account_disabled (bool):
        action (ReportDecisionViewAction):
        decision_note (str):
        handled_at (datetime.datetime):
        id (UUID):
        severity (None | Severity):
        target_id (UUID):
        target_summary (None | str):
        target_type (ReportDecisionViewTargetType):
        target_user_id (None | UUID):
    """

    account_disabled: bool
    action: ReportDecisionViewAction
    decision_note: str
    handled_at: datetime.datetime
    id: UUID
    severity: None | Severity
    target_id: UUID
    target_summary: None | str
    target_type: ReportDecisionViewTargetType
    target_user_id: None | UUID
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        account_disabled = self.account_disabled

        action = self.action.value

        decision_note = self.decision_note

        handled_at = self.handled_at.isoformat()

        id = str(self.id)

        severity: None | str
        if isinstance(self.severity, Severity):
            severity = self.severity.value
        else:
            severity = self.severity

        target_id = str(self.target_id)

        target_summary: None | str
        target_summary = self.target_summary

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
                "id": id,
                "severity": severity,
                "targetId": target_id,
                "targetSummary": target_summary,
                "targetType": target_type,
                "targetUserId": target_user_id,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        account_disabled = d.pop("accountDisabled")

        action = ReportDecisionViewAction(d.pop("action"))

        decision_note = d.pop("decisionNote")

        handled_at = datetime.datetime.fromisoformat(d.pop("handledAt"))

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

        def _parse_target_summary(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        target_summary = _parse_target_summary(d.pop("targetSummary"))

        target_type = ReportDecisionViewTargetType(d.pop("targetType"))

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

        report_decision_view = cls(
            account_disabled=account_disabled,
            action=action,
            decision_note=decision_note,
            handled_at=handled_at,
            id=id,
            severity=severity,
            target_id=target_id,
            target_summary=target_summary,
            target_type=target_type,
            target_user_id=target_user_id,
        )

        report_decision_view.additional_properties = d
        return report_decision_view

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
