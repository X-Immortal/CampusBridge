from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.verification_detail_status import VerificationDetailStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="VerificationDetail")


@_attrs_define
class VerificationDetail:
    """
    Attributes:
        created_at (datetime.datetime | Unset):
        department (str | Unset):
        evidence_url (str | Unset):
        id (int | Unset):
        real_name (str | Unset):
        reject_reason (str | Unset):
        reviewed_at (datetime.datetime | Unset):
        reviewer_id (int | Unset):
        school (str | Unset):
        status (VerificationDetailStatus | Unset): 实名认证审核状态
        student_number (str | Unset):
        user_id (int | Unset):
    """

    created_at: datetime.datetime | Unset = UNSET
    department: str | Unset = UNSET
    evidence_url: str | Unset = UNSET
    id: int | Unset = UNSET
    real_name: str | Unset = UNSET
    reject_reason: str | Unset = UNSET
    reviewed_at: datetime.datetime | Unset = UNSET
    reviewer_id: int | Unset = UNSET
    school: str | Unset = UNSET
    status: VerificationDetailStatus | Unset = UNSET
    student_number: str | Unset = UNSET
    user_id: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        department = self.department

        evidence_url = self.evidence_url

        id = self.id

        real_name = self.real_name

        reject_reason = self.reject_reason

        reviewed_at: str | Unset = UNSET
        if not isinstance(self.reviewed_at, Unset):
            reviewed_at = self.reviewed_at.isoformat()

        reviewer_id = self.reviewer_id

        school = self.school

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        student_number = self.student_number

        user_id = self.user_id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if department is not UNSET:
            field_dict["department"] = department
        if evidence_url is not UNSET:
            field_dict["evidenceUrl"] = evidence_url
        if id is not UNSET:
            field_dict["id"] = id
        if real_name is not UNSET:
            field_dict["realName"] = real_name
        if reject_reason is not UNSET:
            field_dict["rejectReason"] = reject_reason
        if reviewed_at is not UNSET:
            field_dict["reviewedAt"] = reviewed_at
        if reviewer_id is not UNSET:
            field_dict["reviewerId"] = reviewer_id
        if school is not UNSET:
            field_dict["school"] = school
        if status is not UNSET:
            field_dict["status"] = status
        if student_number is not UNSET:
            field_dict["studentNumber"] = student_number
        if user_id is not UNSET:
            field_dict["userId"] = user_id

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

        department = d.pop("department", UNSET)

        evidence_url = d.pop("evidenceUrl", UNSET)

        id = d.pop("id", UNSET)

        real_name = d.pop("realName", UNSET)

        reject_reason = d.pop("rejectReason", UNSET)

        _reviewed_at = d.pop("reviewedAt", UNSET)
        reviewed_at: datetime.datetime | Unset
        if isinstance(_reviewed_at, Unset):
            reviewed_at = UNSET
        else:
            reviewed_at = datetime.datetime.fromisoformat(_reviewed_at)

        reviewer_id = d.pop("reviewerId", UNSET)

        school = d.pop("school", UNSET)

        _status = d.pop("status", UNSET)
        status: VerificationDetailStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = VerificationDetailStatus(_status)

        student_number = d.pop("studentNumber", UNSET)

        user_id = d.pop("userId", UNSET)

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
