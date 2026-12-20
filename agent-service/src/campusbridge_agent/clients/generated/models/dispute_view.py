from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.completion_submission_view import CompletionSubmissionView
    from ..models.evidence import Evidence
    from ..models.task_dispute_view import TaskDisputeView
    from ..models.task_history_view import TaskHistoryView


T = TypeVar("T", bound="DisputeView")


@_attrs_define
class DisputeView:
    """
    Attributes:
        latest_evidence_id (int): 最新补证的任务历史编号，无补证为 0
        dispute (TaskDisputeView | Unset):
        history (list[TaskHistoryView] | Unset):
        images (list[Evidence] | Unset):
        submissions (list[CompletionSubmissionView] | Unset):
    """

    latest_evidence_id: int
    dispute: TaskDisputeView | Unset = UNSET
    history: list[TaskHistoryView] | Unset = UNSET
    images: list[Evidence] | Unset = UNSET
    submissions: list[CompletionSubmissionView] | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        latest_evidence_id = self.latest_evidence_id

        dispute: dict[str, Any] | Unset = UNSET
        if not isinstance(self.dispute, Unset):
            dispute = self.dispute.to_dict()

        history: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.history, Unset):
            history = []
            for history_item_data in self.history:
                history_item = history_item_data.to_dict()
                history.append(history_item)

        images: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.images, Unset):
            images = []
            for images_item_data in self.images:
                images_item = images_item_data.to_dict()
                images.append(images_item)

        submissions: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.submissions, Unset):
            submissions = []
            for submissions_item_data in self.submissions:
                submissions_item = submissions_item_data.to_dict()
                submissions.append(submissions_item)

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "latestEvidenceId": latest_evidence_id,
            }
        )
        if dispute is not UNSET:
            field_dict["dispute"] = dispute
        if history is not UNSET:
            field_dict["history"] = history
        if images is not UNSET:
            field_dict["images"] = images
        if submissions is not UNSET:
            field_dict["submissions"] = submissions

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.completion_submission_view import CompletionSubmissionView
        from ..models.evidence import Evidence
        from ..models.task_dispute_view import TaskDisputeView
        from ..models.task_history_view import TaskHistoryView

        d = dict(src_dict)
        latest_evidence_id = d.pop("latestEvidenceId")

        _dispute = d.pop("dispute", UNSET)
        dispute: TaskDisputeView | Unset
        if isinstance(_dispute, Unset):
            dispute = UNSET
        else:
            dispute = TaskDisputeView.from_dict(_dispute)

        _history = d.pop("history", UNSET)
        history: list[TaskHistoryView] | Unset = UNSET
        if _history is not UNSET:
            history = []
            for history_item_data in _history:
                history_item = TaskHistoryView.from_dict(history_item_data)

                history.append(history_item)

        _images = d.pop("images", UNSET)
        images: list[Evidence] | Unset = UNSET
        if _images is not UNSET:
            images = []
            for images_item_data in _images:
                images_item = Evidence.from_dict(images_item_data)

                images.append(images_item)

        _submissions = d.pop("submissions", UNSET)
        submissions: list[CompletionSubmissionView] | Unset = UNSET
        if _submissions is not UNSET:
            submissions = []
            for submissions_item_data in _submissions:
                submissions_item = CompletionSubmissionView.from_dict(
                    submissions_item_data
                )

                submissions.append(submissions_item)

        dispute_view = cls(
            latest_evidence_id=latest_evidence_id,
            dispute=dispute,
            history=history,
            images=images,
            submissions=submissions,
        )

        dispute_view.additional_properties = d
        return dispute_view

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
