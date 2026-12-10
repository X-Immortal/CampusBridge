from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.task_candidate_view_credit_level import TaskCandidateViewCreditLevel
from ..models.task_candidate_view_status import TaskCandidateViewStatus
from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.review_summary import ReviewSummary


T = TypeVar("T", bound="TaskCandidateView")


@_attrs_define
class TaskCandidateView:
    """
    Attributes:
        applicant_id (int | Unset):
        application_id (int | Unset):
        avatar_url (str | Unset):
        bio (str | Unset):
        campus (str | Unset):
        college (str | Unset):
        created_at (datetime.datetime | Unset):
        credit_level (TaskCandidateViewCreditLevel | Unset): 由信用分确定的信用档位
        credit_score (int | Unset):
        message (str | Unset):
        nickname (str | Unset):
        review_summary (ReviewSummary | Unset):
        status (TaskCandidateViewStatus | Unset):
        verified (bool | Unset):
    """

    applicant_id: int | Unset = UNSET
    application_id: int | Unset = UNSET
    avatar_url: str | Unset = UNSET
    bio: str | Unset = UNSET
    campus: str | Unset = UNSET
    college: str | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    credit_level: TaskCandidateViewCreditLevel | Unset = UNSET
    credit_score: int | Unset = UNSET
    message: str | Unset = UNSET
    nickname: str | Unset = UNSET
    review_summary: ReviewSummary | Unset = UNSET
    status: TaskCandidateViewStatus | Unset = UNSET
    verified: bool | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        applicant_id = self.applicant_id

        application_id = self.application_id

        avatar_url = self.avatar_url

        bio = self.bio

        campus = self.campus

        college = self.college

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        credit_level: str | Unset = UNSET
        if not isinstance(self.credit_level, Unset):
            credit_level = self.credit_level.value

        credit_score = self.credit_score

        message = self.message

        nickname = self.nickname

        review_summary: dict[str, Any] | Unset = UNSET
        if not isinstance(self.review_summary, Unset):
            review_summary = self.review_summary.to_dict()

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
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if credit_level is not UNSET:
            field_dict["creditLevel"] = credit_level
        if credit_score is not UNSET:
            field_dict["creditScore"] = credit_score
        if message is not UNSET:
            field_dict["message"] = message
        if nickname is not UNSET:
            field_dict["nickname"] = nickname
        if review_summary is not UNSET:
            field_dict["reviewSummary"] = review_summary
        if status is not UNSET:
            field_dict["status"] = status
        if verified is not UNSET:
            field_dict["verified"] = verified

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.review_summary import ReviewSummary

        d = dict(src_dict)
        applicant_id = d.pop("applicantId", UNSET)

        application_id = d.pop("applicationId", UNSET)

        avatar_url = d.pop("avatarUrl", UNSET)

        bio = d.pop("bio", UNSET)

        campus = d.pop("campus", UNSET)

        college = d.pop("college", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        _credit_level = d.pop("creditLevel", UNSET)
        credit_level: TaskCandidateViewCreditLevel | Unset
        if isinstance(_credit_level, Unset):
            credit_level = UNSET
        else:
            credit_level = TaskCandidateViewCreditLevel(_credit_level)

        credit_score = d.pop("creditScore", UNSET)

        message = d.pop("message", UNSET)

        nickname = d.pop("nickname", UNSET)

        _review_summary = d.pop("reviewSummary", UNSET)
        review_summary: ReviewSummary | Unset
        if isinstance(_review_summary, Unset):
            review_summary = UNSET
        else:
            review_summary = ReviewSummary.from_dict(_review_summary)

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
            created_at=created_at,
            credit_level=credit_level,
            credit_score=credit_score,
            message=message,
            nickname=nickname,
            review_summary=review_summary,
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
