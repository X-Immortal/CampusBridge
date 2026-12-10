from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="DashboardSummary")


@_attrs_define
class DashboardSummary:
    """
    Attributes:
        active_task_total (int | Unset):
        completed_task_total (int | Unset):
        disputed_task_total (int | Unset):
        pending_content_review_total (int | Unset):
        pending_report_total (int | Unset):
        pending_verification_total (int | Unset):
        post_total (int | Unset):
        task_total (int | Unset):
        updated_at (datetime.datetime | Unset):
        user_total (int | Unset):
        verified_user_total (int | Unset):
    """

    active_task_total: int | Unset = UNSET
    completed_task_total: int | Unset = UNSET
    disputed_task_total: int | Unset = UNSET
    pending_content_review_total: int | Unset = UNSET
    pending_report_total: int | Unset = UNSET
    pending_verification_total: int | Unset = UNSET
    post_total: int | Unset = UNSET
    task_total: int | Unset = UNSET
    updated_at: datetime.datetime | Unset = UNSET
    user_total: int | Unset = UNSET
    verified_user_total: int | Unset = UNSET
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

        updated_at: str | Unset = UNSET
        if not isinstance(self.updated_at, Unset):
            updated_at = self.updated_at.isoformat()

        user_total = self.user_total

        verified_user_total = self.verified_user_total

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if active_task_total is not UNSET:
            field_dict["activeTaskTotal"] = active_task_total
        if completed_task_total is not UNSET:
            field_dict["completedTaskTotal"] = completed_task_total
        if disputed_task_total is not UNSET:
            field_dict["disputedTaskTotal"] = disputed_task_total
        if pending_content_review_total is not UNSET:
            field_dict["pendingContentReviewTotal"] = pending_content_review_total
        if pending_report_total is not UNSET:
            field_dict["pendingReportTotal"] = pending_report_total
        if pending_verification_total is not UNSET:
            field_dict["pendingVerificationTotal"] = pending_verification_total
        if post_total is not UNSET:
            field_dict["postTotal"] = post_total
        if task_total is not UNSET:
            field_dict["taskTotal"] = task_total
        if updated_at is not UNSET:
            field_dict["updatedAt"] = updated_at
        if user_total is not UNSET:
            field_dict["userTotal"] = user_total
        if verified_user_total is not UNSET:
            field_dict["verifiedUserTotal"] = verified_user_total

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        active_task_total = d.pop("activeTaskTotal", UNSET)

        completed_task_total = d.pop("completedTaskTotal", UNSET)

        disputed_task_total = d.pop("disputedTaskTotal", UNSET)

        pending_content_review_total = d.pop("pendingContentReviewTotal", UNSET)

        pending_report_total = d.pop("pendingReportTotal", UNSET)

        pending_verification_total = d.pop("pendingVerificationTotal", UNSET)

        post_total = d.pop("postTotal", UNSET)

        task_total = d.pop("taskTotal", UNSET)

        _updated_at = d.pop("updatedAt", UNSET)
        updated_at: datetime.datetime | Unset
        if isinstance(_updated_at, Unset):
            updated_at = UNSET
        else:
            updated_at = datetime.datetime.fromisoformat(_updated_at)

        user_total = d.pop("userTotal", UNSET)

        verified_user_total = d.pop("verifiedUserTotal", UNSET)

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
