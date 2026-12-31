from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="DashboardSummary")


@_attrs_define
class DashboardSummary:
    """
    Attributes:
        active_task_total (int):
        completed_task_total (int):
        disputed_task_total (int):
        pending_content_review_total (int):
        pending_report_total (int):
        pending_verification_total (int):
        post_total (int):
        task_total (int):
        updated_at (datetime.datetime):
        user_total (int):
        verified_user_total (int):
    """

    active_task_total: int
    completed_task_total: int
    disputed_task_total: int
    pending_content_review_total: int
    pending_report_total: int
    pending_verification_total: int
    post_total: int
    task_total: int
    updated_at: datetime.datetime
    user_total: int
    verified_user_total: int
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        active_task_total = self.active_task_total

        completed_task_total = self.completed_task_total

        disputed_task_total = self.disputed_task_total

        pending_content_review_total = self.pending_content_review_total

        pending_report_total = self.pending_report_total

        pending_verification_total = self.pending_verification_total

        post_total = self.post_total

        task_total = self.task_total

        updated_at = self.updated_at.isoformat()

        user_total = self.user_total

        verified_user_total = self.verified_user_total

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "activeTaskTotal": active_task_total,
                "completedTaskTotal": completed_task_total,
                "disputedTaskTotal": disputed_task_total,
                "pendingContentReviewTotal": pending_content_review_total,
                "pendingReportTotal": pending_report_total,
                "pendingVerificationTotal": pending_verification_total,
                "postTotal": post_total,
                "taskTotal": task_total,
                "updatedAt": updated_at,
                "userTotal": user_total,
                "verifiedUserTotal": verified_user_total,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        active_task_total = d.pop("activeTaskTotal")

        completed_task_total = d.pop("completedTaskTotal")

        disputed_task_total = d.pop("disputedTaskTotal")

        pending_content_review_total = d.pop("pendingContentReviewTotal")

        pending_report_total = d.pop("pendingReportTotal")

        pending_verification_total = d.pop("pendingVerificationTotal")

        post_total = d.pop("postTotal")

        task_total = d.pop("taskTotal")

        updated_at = datetime.datetime.fromisoformat(d.pop("updatedAt"))

        user_total = d.pop("userTotal")

        verified_user_total = d.pop("verifiedUserTotal")

        dashboard_summary = cls(
            active_task_total=active_task_total,
            completed_task_total=completed_task_total,
            disputed_task_total=disputed_task_total,
            pending_content_review_total=pending_content_review_total,
            pending_report_total=pending_report_total,
            pending_verification_total=pending_verification_total,
            post_total=post_total,
            task_total=task_total,
            updated_at=updated_at,
            user_total=user_total,
            verified_user_total=verified_user_total,
        )

        dashboard_summary.additional_properties = d
        return dashboard_summary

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
