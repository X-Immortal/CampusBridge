from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.create_report_target_type import CreateReportTargetType
from ..types import UNSET, Unset

T = TypeVar("T", bound="CreateReport")


@_attrs_define
class CreateReport:
    """
    Attributes:
        description (str):
        reason (str):
        target_type (CreateReportTargetType):
        target_id (int | Unset):
    """

    description: str
    reason: str
    target_type: CreateReportTargetType
    target_id: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        description = self.description

        reason = self.reason

        target_type = self.target_type.value

        target_id = self.target_id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "description": description,
                "reason": reason,
                "targetType": target_type,
            }
        )
        if target_id is not UNSET:
            field_dict["targetId"] = target_id

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        description = d.pop("description")

        reason = d.pop("reason")

        target_type = CreateReportTargetType(d.pop("targetType"))

        target_id = d.pop("targetId", UNSET)

        create_report = cls(
            description=description,
            reason=reason,
            target_type=target_type,
            target_id=target_id,
        )

        create_report.additional_properties = d
        return create_report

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
