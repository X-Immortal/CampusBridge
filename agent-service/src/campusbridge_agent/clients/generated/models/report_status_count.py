from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.report_status_count_code import ReportStatusCountCode
from ..types import UNSET, Unset

T = TypeVar("T", bound="ReportStatusCount")


@_attrs_define
class ReportStatusCount:
    """
    Attributes:
        code (ReportStatusCountCode | Unset): 举报的处理状态
        count (int | Unset):
    """

    code: ReportStatusCountCode | Unset = UNSET
    count: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        code: str | Unset = UNSET
        if not isinstance(self.code, Unset):
            code = self.code.value

        count = self.count

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if code is not UNSET:
            field_dict["code"] = code
        if count is not UNSET:
            field_dict["count"] = count

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        _code = d.pop("code", UNSET)
        code: ReportStatusCountCode | Unset
        if isinstance(_code, Unset):
            code = UNSET
        else:
            code = ReportStatusCountCode(_code)

        count = d.pop("count", UNSET)

        report_status_count = cls(
            code=code,
            count=count,
        )

        report_status_count.additional_properties = d
        return report_status_count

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
