from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.my_report_status import MyReportStatus
from ..models.my_report_target_type import MyReportTargetType
from ..types import UNSET, Unset

T = TypeVar("T", bound="MyReport")


@_attrs_define
class MyReport:
    """
    Attributes:
        created_at (datetime.datetime | Unset):
        description (str | Unset):
        handled_at (datetime.datetime | Unset):
        id (int | Unset):
        moderation_decision_id (int | Unset):
        reason (str | Unset):
        status (MyReportStatus | Unset): 举报的处理状态
        target_id (int | Unset):
        target_summary (str | Unset):
        target_type (MyReportTargetType | Unset):
    """

    created_at: datetime.datetime | Unset = UNSET
    description: str | Unset = UNSET
    handled_at: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    moderation_decision_id: int | Unset = UNSET
    reason: str | Unset = UNSET
    status: MyReportStatus | Unset = UNSET
    target_id: int | Unset = UNSET
    target_summary: str | Unset = UNSET
    target_type: MyReportTargetType | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        description = self.description

        handled_at: str | Unset = UNSET
        if not isinstance(self.handled_at, Unset):
            handled_at = self.handled_at.isoformat()

        id = self.id

        moderation_decision_id = self.moderation_decision_id

        reason = self.reason

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        target_id = self.target_id

        target_summary = self.target_summary

        target_type: str | Unset = UNSET
        if not isinstance(self.target_type, Unset):
            target_type = self.target_type.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if description is not UNSET:
            field_dict["description"] = description
        if handled_at is not UNSET:
            field_dict["handledAt"] = handled_at
        if id is not UNSET:
            field_dict["id"] = id
        if moderation_decision_id is not UNSET:
            field_dict["moderationDecisionId"] = moderation_decision_id
        if reason is not UNSET:
            field_dict["reason"] = reason
        if status is not UNSET:
            field_dict["status"] = status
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
        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        description = d.pop("description", UNSET)

        _handled_at = d.pop("handledAt", UNSET)
        handled_at: datetime.datetime | Unset
        if isinstance(_handled_at, Unset):
            handled_at = UNSET
        else:
            handled_at = datetime.datetime.fromisoformat(_handled_at)

        id = d.pop("id", UNSET)

        moderation_decision_id = d.pop("moderationDecisionId", UNSET)

        reason = d.pop("reason", UNSET)

        _status = d.pop("status", UNSET)
        status: MyReportStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = MyReportStatus(_status)

        target_id = d.pop("targetId", UNSET)

        target_summary = d.pop("targetSummary", UNSET)

        _target_type = d.pop("targetType", UNSET)
        target_type: MyReportTargetType | Unset
        if isinstance(_target_type, Unset):
            target_type = UNSET
        else:
            target_type = MyReportTargetType(_target_type)

        my_report = cls(
            created_at=created_at,
            description=description,
            handled_at=handled_at,
            id=id,
            moderation_decision_id=moderation_decision_id,
            reason=reason,
            status=status,
            target_id=target_id,
            target_summary=target_summary,
            target_type=target_type,
        )

        my_report.additional_properties = d
        return my_report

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
