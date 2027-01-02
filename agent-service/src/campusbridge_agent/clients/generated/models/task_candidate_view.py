from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.campus import Campus
from ..models.task_candidate_view_status import TaskCandidateViewStatus

T = TypeVar("T", bound="TaskCandidateView")


@_attrs_define
class TaskCandidateView:
    """
    Attributes:
        applicant_id (UUID):
        application_id (UUID):
        avatar_url (None | str):
        bio (None | str):
        campus (Campus | None):
        college (None | str):
        completed_count (int):
        created_at (datetime.datetime):
        message (str):
        nickname (None | str):
        positive_rate (float):
        review_count (int):
        status (TaskCandidateViewStatus):
        verified (bool):
    """

    applicant_id: UUID
    application_id: UUID
    avatar_url: None | str
    bio: None | str
    campus: Campus | None
    college: None | str
    completed_count: int
    created_at: datetime.datetime
    message: str
    nickname: None | str
    positive_rate: float
    review_count: int
    status: TaskCandidateViewStatus
    verified: bool
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        applicant_id = str(self.applicant_id)

        application_id = str(self.application_id)

        avatar_url: None | str
        avatar_url = self.avatar_url

        bio: None | str
        bio = self.bio

        campus: None | str
        if isinstance(self.campus, Campus):
            campus = self.campus.value
        else:
            campus = self.campus

        college: None | str
        college = self.college

        completed_count = self.completed_count

        created_at = self.created_at.isoformat()

        message = self.message

        nickname: None | str
        nickname = self.nickname

        positive_rate = self.positive_rate

        review_count = self.review_count

        status = self.status.value

        verified = self.verified

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "applicantId": applicant_id,
                "applicationId": application_id,
                "avatarUrl": avatar_url,
                "bio": bio,
                "campus": campus,
                "college": college,
                "completedCount": completed_count,
                "createdAt": created_at,
                "message": message,
                "nickname": nickname,
                "positiveRate": positive_rate,
                "reviewCount": review_count,
                "status": status,
                "verified": verified,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        applicant_id = UUID(d.pop("applicantId"))

        application_id = UUID(d.pop("applicationId"))

        def _parse_avatar_url(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        avatar_url = _parse_avatar_url(d.pop("avatarUrl"))

        def _parse_bio(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        bio = _parse_bio(d.pop("bio"))

        def _parse_campus(data: object) -> Campus | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                campus_type_0 = Campus(data)

                return campus_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(Campus | None, data)

        campus = _parse_campus(d.pop("campus"))

        def _parse_college(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        college = _parse_college(d.pop("college"))

        completed_count = d.pop("completedCount")

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        message = d.pop("message")

        def _parse_nickname(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        nickname = _parse_nickname(d.pop("nickname"))

        positive_rate = d.pop("positiveRate")

        review_count = d.pop("reviewCount")

        status = TaskCandidateViewStatus(d.pop("status"))

        verified = d.pop("verified")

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
