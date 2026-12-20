from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.report_view_status import ReportViewStatus
from ..models.report_view_target_type import ReportViewTargetType
from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.report_scope import ReportScope
    from ..models.report_view_evidence_snapshot import ReportViewEvidenceSnapshot


T = TypeVar("T", bound="ReportView")


@_attrs_define
class ReportView:
    """
    Attributes:
        created_at (datetime.datetime | Unset):
        description (str | Unset):
        evidence_file_ids (list[int] | Unset):
        evidence_snapshot (ReportViewEvidenceSnapshot | Unset):
        handled_at (datetime.datetime | Unset):
        id (int | Unset):
        moderation_decision_id (int | Unset):
        reason (str | Unset):
        reporter_id (int | Unset):
        scope (ReportScope | Unset): 同一目标下待处理举报的数量和最大编号
        status (ReportViewStatus | Unset): 举报的处理状态
        target_id (int | Unset):
        target_owner_id (int | Unset):
        target_type (ReportViewTargetType | Unset):
    """

    created_at: datetime.datetime | Unset = UNSET
    description: str | Unset = UNSET
    evidence_file_ids: list[int] | Unset = UNSET
    evidence_snapshot: ReportViewEvidenceSnapshot | Unset = UNSET
    handled_at: datetime.datetime | Unset = UNSET
    id: int | Unset = UNSET
    moderation_decision_id: int | Unset = UNSET
    reason: str | Unset = UNSET
    reporter_id: int | Unset = UNSET
    scope: ReportScope | Unset = UNSET
    status: ReportViewStatus | Unset = UNSET
    target_id: int | Unset = UNSET
    target_owner_id: int | Unset = UNSET
    target_type: ReportViewTargetType | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        description = self.description

        evidence_file_ids: list[int] | Unset = UNSET
        if not isinstance(self.evidence_file_ids, Unset):
            evidence_file_ids = self.evidence_file_ids

        evidence_snapshot: dict[str, Any] | Unset = UNSET
        if not isinstance(self.evidence_snapshot, Unset):
            evidence_snapshot = self.evidence_snapshot.to_dict()

        handled_at: str | Unset = UNSET
        if not isinstance(self.handled_at, Unset):
            handled_at = self.handled_at.isoformat()

        id = self.id

        moderation_decision_id = self.moderation_decision_id

        reason = self.reason

        reporter_id = self.reporter_id

        scope: dict[str, Any] | Unset = UNSET
        if not isinstance(self.scope, Unset):
            scope = self.scope.to_dict()

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        target_id = self.target_id

        target_owner_id = self.target_owner_id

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
        if evidence_file_ids is not UNSET:
            field_dict["evidenceFileIds"] = evidence_file_ids
        if evidence_snapshot is not UNSET:
            field_dict["evidenceSnapshot"] = evidence_snapshot
        if handled_at is not UNSET:
            field_dict["handledAt"] = handled_at
        if id is not UNSET:
            field_dict["id"] = id
        if moderation_decision_id is not UNSET:
            field_dict["moderationDecisionId"] = moderation_decision_id
        if reason is not UNSET:
            field_dict["reason"] = reason
        if reporter_id is not UNSET:
            field_dict["reporterId"] = reporter_id
        if scope is not UNSET:
            field_dict["scope"] = scope
        if status is not UNSET:
            field_dict["status"] = status
        if target_id is not UNSET:
            field_dict["targetId"] = target_id
        if target_owner_id is not UNSET:
            field_dict["targetOwnerId"] = target_owner_id
        if target_type is not UNSET:
            field_dict["targetType"] = target_type

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.report_scope import ReportScope
        from ..models.report_view_evidence_snapshot import ReportViewEvidenceSnapshot

        d = dict(src_dict)
        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        description = d.pop("description", UNSET)

        evidence_file_ids = cast(list[int], d.pop("evidenceFileIds", UNSET))

        _evidence_snapshot = d.pop("evidenceSnapshot", UNSET)
        evidence_snapshot: ReportViewEvidenceSnapshot | Unset
        if isinstance(_evidence_snapshot, Unset):
            evidence_snapshot = UNSET
        else:
            evidence_snapshot = ReportViewEvidenceSnapshot.from_dict(_evidence_snapshot)

        _handled_at = d.pop("handledAt", UNSET)
        handled_at: datetime.datetime | Unset
        if isinstance(_handled_at, Unset):
            handled_at = UNSET
        else:
            handled_at = datetime.datetime.fromisoformat(_handled_at)

        id = d.pop("id", UNSET)

        moderation_decision_id = d.pop("moderationDecisionId", UNSET)

        reason = d.pop("reason", UNSET)

        reporter_id = d.pop("reporterId", UNSET)

        _scope = d.pop("scope", UNSET)
        scope: ReportScope | Unset
        if isinstance(_scope, Unset):
            scope = UNSET
        else:
            scope = ReportScope.from_dict(_scope)

        _status = d.pop("status", UNSET)
        status: ReportViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = ReportViewStatus(_status)

        target_id = d.pop("targetId", UNSET)

        target_owner_id = d.pop("targetOwnerId", UNSET)

        _target_type = d.pop("targetType", UNSET)
        target_type: ReportViewTargetType | Unset
        if isinstance(_target_type, Unset):
            target_type = UNSET
        else:
            target_type = ReportViewTargetType(_target_type)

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
