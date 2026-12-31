from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.report_view_status import ReportViewStatus
from ..models.report_view_target_type import ReportViewTargetType

if TYPE_CHECKING:
    from ..models.report_scope import ReportScope
    from ..models.report_view_evidence_snapshot import ReportViewEvidenceSnapshot


T = TypeVar("T", bound="ReportView")


@_attrs_define
class ReportView:
    """
    Attributes:
        created_at (datetime.datetime):
        description (None | str):
        evidence_file_ids (list[int] | None):
        evidence_snapshot (ReportViewEvidenceSnapshot):
        handled_at (datetime.datetime | None):
        id (int):
        moderation_decision_id (int | None):
        reason (str):
        reporter_id (int):
        scope (None | ReportScope):
        status (ReportViewStatus): 举报的处理状态
        target_id (int):
        target_owner_id (int | None):
        target_type (ReportViewTargetType):
    """

    created_at: datetime.datetime
    description: None | str
    evidence_file_ids: list[int] | None
    evidence_snapshot: ReportViewEvidenceSnapshot
    handled_at: datetime.datetime | None
    id: int
    moderation_decision_id: int | None
    reason: str
    reporter_id: int
    scope: None | ReportScope
    status: ReportViewStatus
    target_id: int
    target_owner_id: int | None
    target_type: ReportViewTargetType
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        from ..models.report_scope import ReportScope

        created_at = self.created_at.isoformat()

        description: None | str
        description = self.description

        evidence_file_ids: list[int] | None
        if isinstance(self.evidence_file_ids, list):
            evidence_file_ids = self.evidence_file_ids

        else:
            evidence_file_ids = self.evidence_file_ids

        evidence_snapshot = self.evidence_snapshot.to_dict()

        handled_at: None | str
        if isinstance(self.handled_at, datetime.datetime):
            handled_at = self.handled_at.isoformat()
        else:
            handled_at = self.handled_at

        id = self.id

        moderation_decision_id: int | None
        moderation_decision_id = self.moderation_decision_id

        reason = self.reason

        reporter_id = self.reporter_id

        scope: dict[str, Any] | None
        if isinstance(self.scope, ReportScope):
            scope = self.scope.to_dict()
        else:
            scope = self.scope

        status = self.status.value

        target_id = self.target_id

        target_owner_id: int | None
        target_owner_id = self.target_owner_id

        target_type = self.target_type.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "createdAt": created_at,
                "description": description,
                "evidenceFileIds": evidence_file_ids,
                "evidenceSnapshot": evidence_snapshot,
                "handledAt": handled_at,
                "id": id,
                "moderationDecisionId": moderation_decision_id,
                "reason": reason,
                "reporterId": reporter_id,
                "scope": scope,
                "status": status,
                "targetId": target_id,
                "targetOwnerId": target_owner_id,
                "targetType": target_type,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.report_scope import ReportScope
        from ..models.report_view_evidence_snapshot import ReportViewEvidenceSnapshot

        d = dict(src_dict)
        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        def _parse_description(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        description = _parse_description(d.pop("description"))

        def _parse_evidence_file_ids(data: object) -> list[int] | None:
            if data is None:
                return data
            try:
                if not isinstance(data, list):
                    raise TypeError()
                evidence_file_ids_type_0 = cast(list[int], data)

                return evidence_file_ids_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(list[int] | None, data)

        evidence_file_ids = _parse_evidence_file_ids(d.pop("evidenceFileIds"))

        evidence_snapshot = ReportViewEvidenceSnapshot.from_dict(
            d.pop("evidenceSnapshot")
        )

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

        id = d.pop("id")

        def _parse_moderation_decision_id(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        moderation_decision_id = _parse_moderation_decision_id(
            d.pop("moderationDecisionId")
        )

        reason = d.pop("reason")

        reporter_id = d.pop("reporterId")

        def _parse_scope(data: object) -> None | ReportScope:
            if data is None:
                return data
            try:
                if not isinstance(data, dict):
                    raise TypeError()
                scope_type_0 = ReportScope.from_dict(data)

                return scope_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | ReportScope, data)

        scope = _parse_scope(d.pop("scope"))

        status = ReportViewStatus(d.pop("status"))

        target_id = d.pop("targetId")

        def _parse_target_owner_id(data: object) -> int | None:
            if data is None:
                return data
            return cast(int | None, data)

        target_owner_id = _parse_target_owner_id(d.pop("targetOwnerId"))

        target_type = ReportViewTargetType(d.pop("targetType"))

        report_view = cls(
            created_at=created_at,
            description=description,
            evidence_file_ids=evidence_file_ids,
            evidence_snapshot=evidence_snapshot,
            handled_at=handled_at,
            id=id,
            moderation_decision_id=moderation_decision_id,
            reason=reason,
            reporter_id=reporter_id,
            scope=scope,
            status=status,
            target_id=target_id,
            target_owner_id=target_owner_id,
            target_type=target_type,
        )

        report_view.additional_properties = d
        return report_view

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
