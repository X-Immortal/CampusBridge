from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.verification_detail_status import VerificationDetailStatus

T = TypeVar("T", bound="VerificationDetail")


@_attrs_define
class VerificationDetail:
    """
    Attributes:
        created_at (datetime.datetime):
        department (None | str):
        evidence_url (str):
        id (UUID):
        real_name (str):
        reject_reason (None | str):
        reviewed_at (datetime.datetime | None):
        reviewer_id (None | UUID):
        school (str):
        status (VerificationDetailStatus): 实名认证审核状态
        student_number (str):
        user_id (UUID):
    """

    created_at: datetime.datetime
    department: None | str
    evidence_url: str
    id: UUID
    real_name: str
    reject_reason: None | str
    reviewed_at: datetime.datetime | None
    reviewer_id: None | UUID
    school: str
    status: VerificationDetailStatus
    student_number: str
    user_id: UUID
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at = self.created_at.isoformat()

        department: None | str
        department = self.department

        evidence_url = self.evidence_url

        id = str(self.id)

        real_name = self.real_name

        reject_reason: None | str
        reject_reason = self.reject_reason

        reviewed_at: None | str
        if isinstance(self.reviewed_at, datetime.datetime):
            reviewed_at = self.reviewed_at.isoformat()
        else:
            reviewed_at = self.reviewed_at

        reviewer_id: None | str
        if isinstance(self.reviewer_id, UUID):
            reviewer_id = str(self.reviewer_id)
        else:
            reviewer_id = self.reviewer_id

        school = self.school

        status = self.status.value

        student_number = self.student_number

        user_id = str(self.user_id)

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "createdAt": created_at,
                "department": department,
                "evidenceUrl": evidence_url,
                "id": id,
                "realName": real_name,
                "rejectReason": reject_reason,
                "reviewedAt": reviewed_at,
                "reviewerId": reviewer_id,
                "school": school,
                "status": status,
                "studentNumber": student_number,
                "userId": user_id,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        def _parse_department(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        department = _parse_department(d.pop("department"))

        evidence_url = d.pop("evidenceUrl")

        id = UUID(d.pop("id"))

        real_name = d.pop("realName")

        def _parse_reject_reason(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        reject_reason = _parse_reject_reason(d.pop("rejectReason"))

        def _parse_reviewed_at(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                reviewed_at_type_0 = datetime.datetime.fromisoformat(data)

                return reviewed_at_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        reviewed_at = _parse_reviewed_at(d.pop("reviewedAt"))

        def _parse_reviewer_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                reviewer_id_type_0 = UUID(data)

                return reviewer_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        reviewer_id = _parse_reviewer_id(d.pop("reviewerId"))

        school = d.pop("school")

        status = VerificationDetailStatus(d.pop("status"))

        student_number = d.pop("studentNumber")

        user_id = UUID(d.pop("userId"))

        verification_detail = cls(
            created_at=created_at,
            department=department,
            evidence_url=evidence_url,
            id=id,
            real_name=real_name,
            reject_reason=reject_reason,
            reviewed_at=reviewed_at,
            reviewer_id=reviewer_id,
            school=school,
            status=status,
            student_number=student_number,
            user_id=user_id,
        )

        verification_detail.additional_properties = d
        return verification_detail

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
