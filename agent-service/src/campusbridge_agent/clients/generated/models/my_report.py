from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.my_report_status import MyReportStatus
from ..models.my_report_target_type import MyReportTargetType

T = TypeVar("T", bound="MyReport")


@_attrs_define
class MyReport:
    """
    Attributes:
        created_at (datetime.datetime):
        description (None | str):
        handled_at (datetime.datetime | None):
        id (UUID):
        moderation_decision_id (None | UUID):
        reason (str):
        status (MyReportStatus): 举报的处理状态
        target_id (UUID):
        target_summary (None | str):
        target_type (MyReportTargetType):
    """

    created_at: datetime.datetime
    description: None | str
    handled_at: datetime.datetime | None
    id: UUID
    moderation_decision_id: None | UUID
    reason: str
    status: MyReportStatus
    target_id: UUID
    target_summary: None | str
    target_type: MyReportTargetType
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at = self.created_at.isoformat()

        description: None | str
        description = self.description

        handled_at: None | str
        if isinstance(self.handled_at, datetime.datetime):
            handled_at = self.handled_at.isoformat()
        else:
            handled_at = self.handled_at

        id = str(self.id)

        moderation_decision_id: None | str
        if isinstance(self.moderation_decision_id, UUID):
            moderation_decision_id = str(self.moderation_decision_id)
        else:
            moderation_decision_id = self.moderation_decision_id

        reason = self.reason

        status = self.status.value

        target_id = str(self.target_id)

        target_summary: None | str
        target_summary = self.target_summary

        target_type = self.target_type.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "createdAt": created_at,
                "description": description,
                "handledAt": handled_at,
                "id": id,
                "moderationDecisionId": moderation_decision_id,
                "reason": reason,
                "status": status,
                "targetId": target_id,
                "targetSummary": target_summary,
                "targetType": target_type,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        def _parse_description(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        description = _parse_description(d.pop("description"))

        def _parse_handled_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                handled_at_type_0 = datetime.datetime.fromisoformat(data)

                return handled_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        handled_at = _parse_handled_at(d.pop("handledAt"))

        id = UUID(d.pop("id"))

        def _parse_moderation_decision_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                moderation_decision_id_type_0 = UUID(data)

                return moderation_decision_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        moderation_decision_id = _parse_moderation_decision_id(
            d.pop("moderationDecisionId")
        )

        reason = d.pop("reason")

        status = MyReportStatus(d.pop("status"))

        target_id = UUID(d.pop("targetId"))

        def _parse_target_summary(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        target_summary = _parse_target_summary(d.pop("targetSummary"))

        target_type = MyReportTargetType(d.pop("targetType"))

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
