from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.fulfillment_view import FulfillmentView
    from ..models.public_task_summary import PublicTaskSummary


T = TypeVar("T", bound="MyFulfillmentView")


@_attrs_define
class MyFulfillmentView:
    """
    Attributes:
        fulfillment (FulfillmentView | Unset):
        task (PublicTaskSummary | Unset): 公开主页上的任务摘要
    """

    fulfillment: FulfillmentView | Unset = UNSET
    task: PublicTaskSummary | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        fulfillment: dict[str, Any] | Unset = UNSET
        if not isinstance(self.fulfillment, Unset):
            fulfillment = self.fulfillment.to_dict()

        task: dict[str, Any] | Unset = UNSET
        if not isinstance(self.task, Unset):
            task = self.task.to_dict()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if fulfillment is not UNSET:
            field_dict["fulfillment"] = fulfillment
        if task is not UNSET:
            field_dict["task"] = task

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.fulfillment_view import FulfillmentView
        from ..models.public_task_summary import PublicTaskSummary

        d = dict(src_dict)
        _fulfillment = d.pop("fulfillment", UNSET)
        fulfillment: FulfillmentView | Unset
        if isinstance(_fulfillment, Unset):
            fulfillment = UNSET
        else:
            fulfillment = FulfillmentView.from_dict(_fulfillment)

        _task = d.pop("task", UNSET)
        task: PublicTaskSummary | Unset
        if isinstance(_task, Unset):
            task = UNSET
        else:
            task = PublicTaskSummary.from_dict(_task)

        my_fulfillment_view = cls(
            fulfillment=fulfillment,
            task=task,
        )

        my_fulfillment_view.additional_properties = d
        return my_fulfillment_view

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
