from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.moderation_decision_view_action import ModerationDecisionViewAction
from ..models.moderation_decision_view_severity import ModerationDecisionViewSeverity
from ..models.moderation_decision_view_target_type import (
    ModerationDecisionViewTargetType,
)
from ..types import UNSET, Unset

T = TypeVar("T", bound="ModerationDecisionView")


@_attrs_define
class ModerationDecisionView:
    """
    Attributes:
        account_disabled (bool | Unset):
        action (ModerationDecisionViewAction | Unset):
        credit_deducted (int | Unset):
        decision_note (str | Unset):
        handled_at (datetime.datetime | Unset):
        handler_id (int | Unset):
        id (int | Unset):
        severity (ModerationDecisionViewSeverity | Unset): 举报处罚等级
        target_id (int | Unset):
        target_type (ModerationDecisionViewTargetType | Unset):
        target_user_id (int | Unset):
    """

    account_disabled: bool | Unset = UNSET
    action: ModerationDecisionViewAction | Unset = UNSET
    credit_deducted: int | Unset = UNSET
    decision_note: str | Unset = UNSET
    handled_at: datetime.datetime | Unset = UNSET
    handler_id: int | Unset = UNSET
    id: int | Unset = UNSET
    severity: ModerationDecisionViewSeverity | Unset = UNSET
    target_id: int | Unset = UNSET
    target_type: ModerationDecisionViewTargetType | Unset = UNSET
    target_user_id: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        account_disabled = self.account_disabled

        action: str | Unset = UNSET
        if not isinstance(self.action, Unset):
            action = self.action.value

        credit_deducted = self.credit_deducted

        decision_note = self.decision_note

        handled_at: str | Unset = UNSET
        if not isinstance(self.handled_at, Unset):
            handled_at = self.handled_at.isoformat()

        handler_id = self.handler_id

        id = self.id

        severity: str | Unset = UNSET
        if not isinstance(self.severity, Unset):
            severity = self.severity.value

        target_id = self.target_id

        target_type: str | Unset = UNSET
        if not isinstance(self.target_type, Unset):
            target_type = self.target_type.value

        target_user_id = self.target_user_id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if account_disabled is not UNSET:
            field_dict["accountDisabled"] = account_disabled
        if action is not UNSET:
            field_dict["action"] = action
        if credit_deducted is not UNSET:
            field_dict["creditDeducted"] = credit_deducted
        if decision_note is not UNSET:
            field_dict["decisionNote"] = decision_note
        if handled_at is not UNSET:
            field_dict["handledAt"] = handled_at
        if handler_id is not UNSET:
            field_dict["handlerId"] = handler_id
        if id is not UNSET:
            field_dict["id"] = id
        if severity is not UNSET:
            field_dict["severity"] = severity
        if target_id is not UNSET:
            field_dict["targetId"] = target_id
        if target_type is not UNSET:
            field_dict["targetType"] = target_type
        if target_user_id is not UNSET:
            field_dict["targetUserId"] = target_user_id

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        account_disabled = d.pop("accountDisabled", UNSET)

        _action = d.pop("action", UNSET)
        action: ModerationDecisionViewAction | Unset
        if isinstance(_action, Unset):
            action = UNSET
        else:
            action = ModerationDecisionViewAction(_action)

        credit_deducted = d.pop("creditDeducted", UNSET)

        decision_note = d.pop("decisionNote", UNSET)

        _handled_at = d.pop("handledAt", UNSET)
        handled_at: datetime.datetime | Unset
        if isinstance(_handled_at, Unset):
            handled_at = UNSET
        else:
            handled_at = datetime.datetime.fromisoformat(_handled_at)

        handler_id = d.pop("handlerId", UNSET)

        id = d.pop("id", UNSET)

        _severity = d.pop("severity", UNSET)
        severity: ModerationDecisionViewSeverity | Unset
        if isinstance(_severity, Unset):
            severity = UNSET
        else:
            severity = ModerationDecisionViewSeverity(_severity)

        target_id = d.pop("targetId", UNSET)

        _target_type = d.pop("targetType", UNSET)
        target_type: ModerationDecisionViewTargetType | Unset
        if isinstance(_target_type, Unset):
            target_type = UNSET
        else:
            target_type = ModerationDecisionViewTargetType(_target_type)

        target_user_id = d.pop("targetUserId", UNSET)

        moderation_decision_view = cls(
            account_disabled=account_disabled,
            action=action,
            credit_deducted=credit_deducted,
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
