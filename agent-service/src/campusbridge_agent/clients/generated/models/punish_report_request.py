from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.punish_report_request_severity import PunishReportRequestSeverity
from ..types import UNSET, Unset

T = TypeVar("T", bound="PunishReportRequest")


@_attrs_define
class PunishReportRequest:
    """举报裁决的处罚等级及说明

    Attributes:
        decision_note (str):
        severity (PunishReportRequestSeverity): 举报处罚等级
        disable_account (bool | Unset):
        disable_days (int | Unset):
    """

    decision_note: str
    severity: PunishReportRequestSeverity
    disable_account: bool | Unset = UNSET
    disable_days: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        decision_note = self.decision_note

        severity = self.severity.value

        disable_account = self.disable_account

        disable_days = self.disable_days

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "decisionNote": decision_note,
                "severity": severity,
            }
        )
        if disable_account is not UNSET:
            field_dict["disableAccount"] = disable_account
        if disable_days is not UNSET:
            field_dict["disableDays"] = disable_days

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        decision_note = d.pop("decisionNote")

        severity = PunishReportRequestSeverity(d.pop("severity"))

        disable_account = d.pop("disableAccount", UNSET)

        disable_days = d.pop("disableDays", UNSET)

        punish_report_request = cls(
            decision_note=decision_note,
            severity=severity,
            disable_account=disable_account,
            disable_days=disable_days,
        )

        punish_report_request.additional_properties = d
        return punish_report_request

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
