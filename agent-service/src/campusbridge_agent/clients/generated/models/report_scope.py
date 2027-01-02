from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="ReportScope")


@_attrs_define
class ReportScope:
    """同一目标下待处理举报的数量和最新举报 ID

    Attributes:
        latest_report_id (UUID):
        report_count (int):
    """

    latest_report_id: UUID
    report_count: int
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        latest_report_id = str(self.latest_report_id)

        report_count = self.report_count

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "latestReportId": latest_report_id,
                "reportCount": report_count,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        latest_report_id = UUID(d.pop("latestReportId"))

        report_count = d.pop("reportCount")

        report_scope = cls(
            latest_report_id=latest_report_id,
            report_count=report_count,
        )

        report_scope.additional_properties = d
        return report_scope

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
