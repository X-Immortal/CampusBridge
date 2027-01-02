from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.report_group_target_type import ReportGroupTargetType

T = TypeVar("T", bound="ReportGroup")


@_attrs_define
class ReportGroup:
    """同一举报目标下待处理工单的聚合

    Attributes:
        last_reported_at (datetime.datetime):
        latest_report_id (UUID):
        report_count (int):
        target_id (UUID):
        target_summary (None | str): 最近一次举报记录的目标摘要
        target_type (ReportGroupTargetType):
    """

    last_reported_at: datetime.datetime
    latest_report_id: UUID
    report_count: int
    target_id: UUID
    target_summary: None | str
    target_type: ReportGroupTargetType
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        last_reported_at = self.last_reported_at.isoformat()

        latest_report_id = str(self.latest_report_id)

        report_count = self.report_count

        target_id = str(self.target_id)

        target_summary: None | str
        target_summary = self.target_summary

        target_type = self.target_type.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "lastReportedAt": last_reported_at,
                "latestReportId": latest_report_id,
                "reportCount": report_count,
                "targetId": target_id,
                "targetSummary": target_summary,
                "targetType": target_type,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        last_reported_at = datetime.datetime.fromisoformat(d.pop("lastReportedAt"))

        latest_report_id = UUID(d.pop("latestReportId"))

        report_count = d.pop("reportCount")

        target_id = UUID(d.pop("targetId"))

        def _parse_target_summary(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        target_summary = _parse_target_summary(d.pop("targetSummary"))

        target_type = ReportGroupTargetType(d.pop("targetType"))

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
