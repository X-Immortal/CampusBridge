from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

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
        dispute (TaskDisputeView): 履约争议。管理列表仅返回摘要，发起人、发起角色和原因均为 null
        history (list[TaskHistoryView]):
        images (list[Evidence]):
        latest_evidence_id (int): 最新补证的任务历史编号，无补证为 0
        submissions (list[CompletionSubmissionView]):
    """

    dispute: TaskDisputeView
    history: list[TaskHistoryView]
    images: list[Evidence]
    latest_evidence_id: int
    submissions: list[CompletionSubmissionView]
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        dispute = self.dispute.to_dict()

        history = []
        for history_item_data in self.history:
            history_item = history_item_data.to_dict()
            history.append(history_item)

        images = []
        for images_item_data in self.images:
            images_item = images_item_data.to_dict()
            images.append(images_item)

        latest_evidence_id = self.latest_evidence_id

        submissions = []
        for submissions_item_data in self.submissions:
            submissions_item = submissions_item_data.to_dict()
            submissions.append(submissions_item)

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "dispute": dispute,
                "history": history,
                "images": images,
                "latestEvidenceId": latest_evidence_id,
                "submissions": submissions,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.completion_submission_view import CompletionSubmissionView
        from ..models.evidence import Evidence
        from ..models.task_dispute_view import TaskDisputeView
        from ..models.task_history_view import TaskHistoryView

        d = dict(src_dict)
        dispute = TaskDisputeView.from_dict(d.pop("dispute"))

        history = []
        _history = d.pop("history")
        for history_item_data in _history:
            history_item = TaskHistoryView.from_dict(history_item_data)

            history.append(history_item)

        images = []
        _images = d.pop("images")
        for images_item_data in _images:
            images_item = Evidence.from_dict(images_item_data)

            images.append(images_item)

        latest_evidence_id = d.pop("latestEvidenceId")

        submissions = []
        _submissions = d.pop("submissions")
        for submissions_item_data in _submissions:
            submissions_item = CompletionSubmissionView.from_dict(submissions_item_data)

            submissions.append(submissions_item)

        dispute_view = cls(
            dispute=dispute,
            history=history,
            images=images,
            latest_evidence_id=latest_evidence_id,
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
