from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.report_group_target_type import ReportGroupTargetType
from ..types import UNSET, Unset

T = TypeVar("T", bound="ReportGroup")


@_attrs_define
class ReportGroup:
    """同一举报目标下待处理工单的聚合

    Attributes:
        last_reported_at (datetime.datetime | Unset):
        latest_report_id (int | Unset):
        report_count (int | Unset):
        target_id (int | Unset):
        target_summary (str | Unset): 最近一次举报记录的目标摘要
        target_type (ReportGroupTargetType | Unset):
    """

    last_reported_at: datetime.datetime | Unset = UNSET
    latest_report_id: int | Unset = UNSET
    report_count: int | Unset = UNSET
    target_id: int | Unset = UNSET
    target_summary: str | Unset = UNSET
    target_type: ReportGroupTargetType | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        last_reported_at: str | Unset = UNSET
        if not isinstance(self.last_reported_at, Unset):
            last_reported_at = self.last_reported_at.isoformat()

        latest_report_id = self.latest_report_id

        report_count = self.report_count

        target_id = self.target_id

        target_summary = self.target_summary

        target_type: str | Unset = UNSET
        if not isinstance(self.target_type, Unset):
            target_type = self.target_type.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if last_reported_at is not UNSET:
            field_dict["lastReportedAt"] = last_reported_at
        if latest_report_id is not UNSET:
            field_dict["latestReportId"] = latest_report_id
        if report_count is not UNSET:
            field_dict["reportCount"] = report_count
        if target_id is not UNSET:
            field_dict["targetId"] = target_id
        if target_summary is not UNSET:
            field_dict["targetSummary"] = target_summary
        if target_type is not UNSET:
            field_dict["targetType"] = target_type

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        _last_reported_at = d.pop("lastReportedAt", UNSET)
        last_reported_at: datetime.datetime | Unset
        if isinstance(_last_reported_at, Unset):
            last_reported_at = UNSET
        else:
            last_reported_at = datetime.datetime.fromisoformat(_last_reported_at)

        latest_report_id = d.pop("latestReportId", UNSET)

        report_count = d.pop("reportCount", UNSET)

        target_id = d.pop("targetId", UNSET)

        target_summary = d.pop("targetSummary", UNSET)

        _target_type = d.pop("targetType", UNSET)
        target_type: ReportGroupTargetType | Unset
        if isinstance(_target_type, Unset):
            target_type = UNSET
        else:
            target_type = ReportGroupTargetType(_target_type)

        report_group = cls(
            last_reported_at=last_reported_at,
            latest_report_id=latest_report_id,
            report_count=report_count,
            target_id=target_id,
            target_summary=target_summary,
            target_type=target_type,
        )

        report_group.additional_properties = d
        return report_group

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
