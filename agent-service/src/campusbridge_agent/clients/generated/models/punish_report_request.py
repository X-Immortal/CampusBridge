from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.punish_report_request_severity import PunishReportRequestSeverity
from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.report_scope import ReportScope


T = TypeVar("T", bound="PunishReportRequest")


@_attrs_define
class PunishReportRequest:
    """举报裁决的处罚等级及说明

    Attributes:
        decision_note (str):
        scope (ReportScope): 同一目标下待处理举报的数量和最新举报 ID
        severity (PunishReportRequestSeverity): 举报处罚等级
        disable_account (bool | None | Unset): 省略或传入 null 时不封禁账号 Default: False.
        disable_days (int | None | Unset):
    """

    decision_note: str
    scope: ReportScope
    severity: PunishReportRequestSeverity
    disable_account: bool | None | Unset = False
    disable_days: int | None | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        decision_note = self.decision_note

        scope = self.scope.to_dict()

        severity = self.severity.value

        disable_account: bool | None | Unset
        if isinstance(self.disable_account, Unset):
            disable_account = UNSET
        else:
            disable_account = self.disable_account

        disable_days: int | None | Unset
        if isinstance(self.disable_days, Unset):
            disable_days = UNSET
        else:
            disable_days = self.disable_days

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "decisionNote": decision_note,
                "scope": scope,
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
        from ..models.report_scope import ReportScope

        d = dict(src_dict)
        decision_note = d.pop("decisionNote")

        scope = ReportScope.from_dict(d.pop("scope"))

        severity = PunishReportRequestSeverity(d.pop("severity"))

        def _parse_disable_account(data: object) -> bool | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(bool | None | Unset, data)

        disable_account = _parse_disable_account(d.pop("disableAccount", UNSET))

        def _parse_disable_days(data: object) -> int | None | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(int | None | Unset, data)

        disable_days = _parse_disable_days(d.pop("disableDays", UNSET))

        punish_report_request = cls(
            decision_note=decision_note,
            scope=scope,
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
