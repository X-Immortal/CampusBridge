from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.task_candidate_view_campus import TaskCandidateViewCampus
from ..models.task_candidate_view_status import TaskCandidateViewStatus
from ..types import UNSET, Unset

T = TypeVar("T", bound="TaskCandidateView")


@_attrs_define
class TaskCandidateView:
    """
    Attributes:
        applicant_id (int | Unset):
        application_id (int | Unset):
        avatar_url (str | Unset):
        bio (str | Unset):
        campus (TaskCandidateViewCampus | Unset):
        college (str | Unset):
        completed_count (int | Unset):
        created_at (datetime.datetime | Unset):
        message (str | Unset):
        nickname (str | Unset):
        positive_rate (float | Unset):
        review_count (int | Unset):
        status (TaskCandidateViewStatus | Unset):
        verified (bool | Unset):
    """

    applicant_id: int | Unset = UNSET
    application_id: int | Unset = UNSET
    avatar_url: str | Unset = UNSET
    bio: str | Unset = UNSET
    campus: TaskCandidateViewCampus | Unset = UNSET
    college: str | Unset = UNSET
    completed_count: int | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    message: str | Unset = UNSET
    nickname: str | Unset = UNSET
    positive_rate: float | Unset = UNSET
    review_count: int | Unset = UNSET
    status: TaskCandidateViewStatus | Unset = UNSET
    verified: bool | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        applicant_id = self.applicant_id

        application_id = self.application_id

        avatar_url = self.avatar_url

        bio = self.bio

        campus: str | Unset = UNSET
        if not isinstance(self.campus, Unset):
            campus = self.campus.value

        college = self.college

        completed_count = self.completed_count

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        message = self.message

        nickname = self.nickname

        positive_rate = self.positive_rate

        review_count = self.review_count

        status: str | Unset = UNSET
        if not isinstance(self.status, Unset):
            status = self.status.value

        verified = self.verified

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if applicant_id is not UNSET:
            field_dict["applicantId"] = applicant_id
        if application_id is not UNSET:
            field_dict["applicationId"] = application_id
        if avatar_url is not UNSET:
            field_dict["avatarUrl"] = avatar_url
        if bio is not UNSET:
            field_dict["bio"] = bio
        if campus is not UNSET:
            field_dict["campus"] = campus
        if college is not UNSET:
            field_dict["college"] = college
        if completed_count is not UNSET:
            field_dict["completedCount"] = completed_count
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if message is not UNSET:
            field_dict["message"] = message
        if nickname is not UNSET:
            field_dict["nickname"] = nickname
        if positive_rate is not UNSET:
            field_dict["positiveRate"] = positive_rate
        if review_count is not UNSET:
            field_dict["reviewCount"] = review_count
        if status is not UNSET:
            field_dict["status"] = status
        if verified is not UNSET:
            field_dict["verified"] = verified

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        applicant_id = d.pop("applicantId", UNSET)

        application_id = d.pop("applicationId", UNSET)

        avatar_url = d.pop("avatarUrl", UNSET)

        bio = d.pop("bio", UNSET)

        _campus = d.pop("campus", UNSET)
        campus: TaskCandidateViewCampus | Unset
        if isinstance(_campus, Unset):
            campus = UNSET
        else:
            campus = TaskCandidateViewCampus(_campus)

        college = d.pop("college", UNSET)

        completed_count = d.pop("completedCount", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        message = d.pop("message", UNSET)

        nickname = d.pop("nickname", UNSET)

        positive_rate = d.pop("positiveRate", UNSET)

        review_count = d.pop("reviewCount", UNSET)

        _status = d.pop("status", UNSET)
        status: TaskCandidateViewStatus | Unset
        if isinstance(_status, Unset):
            status = UNSET
        else:
            status = TaskCandidateViewStatus(_status)

        verified = d.pop("verified", UNSET)

        task_candidate_view = cls(
            applicant_id=applicant_id,
            application_id=application_id,
            avatar_url=avatar_url,
            bio=bio,
            campus=campus,
            college=college,
            completed_count=completed_count,
            created_at=created_at,
            message=message,
            nickname=nickname,
            positive_rate=positive_rate,
            review_count=review_count,
            status=status,
            verified=verified,
        )

        task_candidate_view.additional_properties = d
        return task_candidate_view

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
