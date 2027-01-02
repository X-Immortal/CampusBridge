from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.create_report_target_type import CreateReportTargetType

T = TypeVar("T", bound="CreateReport")


@_attrs_define
class CreateReport:
    """
    Attributes:
        description (str):
        reason (str):
        target_id (UUID):
        target_type (CreateReportTargetType):
    """

    description: str
    reason: str
    target_id: UUID
    target_type: CreateReportTargetType
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        description = self.description

        reason = self.reason

        target_id = str(self.target_id)

        target_type = self.target_type.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "description": description,
                "reason": reason,
                "targetId": target_id,
                "targetType": target_type,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        description = d.pop("description")

        reason = d.pop("reason")

        target_id = UUID(d.pop("targetId"))

        target_type = CreateReportTargetType(d.pop("targetType"))

        create_report = cls(
            description=description,
            reason=reason,
            target_id=target_id,
            target_type=target_type,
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
