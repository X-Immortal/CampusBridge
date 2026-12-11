from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.completion_submission_view import CompletionSubmissionView
    from ..models.fulfillment_history_view import FulfillmentHistoryView
    from ..models.public_task_summary import PublicTaskSummary
    from ..models.task_dispute_view import TaskDisputeView
    from ..models.task_fulfillment_view import TaskFulfillmentView


T = TypeVar("T", bound="FulfillmentDetailView")


@_attrs_define
class FulfillmentDetailView:
    """
    Attributes:
        dispute (TaskDisputeView | Unset):
        fulfillment (TaskFulfillmentView | Unset):
        history (list[FulfillmentHistoryView] | Unset):
        route_hint (None | str | Unset): 按本次履约参与关系和状态展示
        submissions (list[CompletionSubmissionView] | Unset):
        task (PublicTaskSummary | Unset): 公开主页上的任务摘要
    """

    dispute: TaskDisputeView | Unset = UNSET
    fulfillment: TaskFulfillmentView | Unset = UNSET
    history: list[FulfillmentHistoryView] | Unset = UNSET
    route_hint: None | str | Unset = UNSET
    submissions: list[CompletionSubmissionView] | Unset = UNSET
    task: PublicTaskSummary | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        dispute: dict[str, Any] | Unset = UNSET
        if not isinstance(self.dispute, Unset):
            dispute = self.dispute.to_dict()

        fulfillment: dict[str, Any] | Unset = UNSET
        if not isinstance(self.fulfillment, Unset):
            fulfillment = self.fulfillment.to_dict()

        history: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.history, Unset):
            history = []
            for history_item_data in self.history:
                history_item = history_item_data.to_dict()
                history.append(history_item)

        route_hint: None | str | Unset
        if isinstance(self.route_hint, Unset):
            route_hint = UNSET
        else:
            route_hint = self.route_hint

        submissions: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.submissions, Unset):
            submissions = []
            for submissions_item_data in self.submissions:
                submissions_item = submissions_item_data.to_dict()
                submissions.append(submissions_item)

        task: dict[str, Any] | Unset = UNSET
        if not isinstance(self.task, Unset):
            task = self.task.to_dict()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if dispute is not UNSET:
            field_dict["dispute"] = dispute
        if fulfillment is not UNSET:
            field_dict["fulfillment"] = fulfillment
        if history is not UNSET:
            field_dict["history"] = history
        if route_hint is not UNSET:
            field_dict["routeHint"] = route_hint
        if submissions is not UNSET:
            field_dict["submissions"] = submissions
        if task is not UNSET:
            field_dict["task"] = task

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.completion_submission_view import CompletionSubmissionView
        from ..models.fulfillment_history_view import FulfillmentHistoryView
        from ..models.public_task_summary import PublicTaskSummary
        from ..models.task_dispute_view import TaskDisputeView
        from ..models.task_fulfillment_view import TaskFulfillmentView

        d = dict(src_dict)
        _dispute = d.pop("dispute", UNSET)
        dispute: TaskDisputeView | Unset
        if isinstance(_dispute, Unset):
            dispute = UNSET
        else:
            dispute = TaskDisputeView.from_dict(_dispute)

        _fulfillment = d.pop("fulfillment", UNSET)
        fulfillment: TaskFulfillmentView | Unset
        if isinstance(_fulfillment, Unset):
            fulfillment = UNSET
        else:
            fulfillment = TaskFulfillmentView.from_dict(_fulfillment)

        _history = d.pop("history", UNSET)
        history: list[FulfillmentHistoryView] | Unset = UNSET
        if _history is not UNSET:
            history = []
            for history_item_data in _history:
                history_item = FulfillmentHistoryView.from_dict(history_item_data)

                history.append(history_item)

        def _parse_route_hint(data: object) -> None | str | Unset:
            if data is None:
                return data
            if isinstance(data, Unset):
                return data
            return cast(None | str | Unset, data)

        route_hint = _parse_route_hint(d.pop("routeHint", UNSET))

        _submissions = d.pop("submissions", UNSET)
        submissions: list[CompletionSubmissionView] | Unset = UNSET
        if _submissions is not UNSET:
            submissions = []
            for submissions_item_data in _submissions:
                submissions_item = CompletionSubmissionView.from_dict(
                    submissions_item_data
                )

                submissions.append(submissions_item)

        _task = d.pop("task", UNSET)
        task: PublicTaskSummary | Unset
        if isinstance(_task, Unset):
            task = UNSET
        else:
            task = PublicTaskSummary.from_dict(_task)

        fulfillment_detail_view = cls(
            dispute=dispute,
            fulfillment=fulfillment,
            history=history,
            route_hint=route_hint,
            submissions=submissions,
            task=task,
        )

        fulfillment_detail_view.additional_properties = d
        return fulfillment_detail_view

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
