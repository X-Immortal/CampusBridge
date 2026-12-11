from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.applied_task_view import AppliedTaskView
    from ..models.task_application_view import TaskApplicationView


T = TypeVar("T", bound="MyTaskApplicationView")


@_attrs_define
class MyTaskApplicationView:
    """
    Attributes:
        application (TaskApplicationView | Unset):
        task (AppliedTaskView | Unset):
    """

    application: TaskApplicationView | Unset = UNSET
    task: AppliedTaskView | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        application: dict[str, Any] | Unset = UNSET
        if not isinstance(self.application, Unset):
            application = self.application.to_dict()

        task: dict[str, Any] | Unset = UNSET
        if not isinstance(self.task, Unset):
            task = self.task.to_dict()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if application is not UNSET:
            field_dict["application"] = application
        if task is not UNSET:
            field_dict["task"] = task

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.applied_task_view import AppliedTaskView
        from ..models.task_application_view import TaskApplicationView

        d = dict(src_dict)
        _application = d.pop("application", UNSET)
        application: TaskApplicationView | Unset
        if isinstance(_application, Unset):
            application = UNSET
        else:
            application = TaskApplicationView.from_dict(_application)

        _task = d.pop("task", UNSET)
        task: AppliedTaskView | Unset
        if isinstance(_task, Unset):
            task = UNSET
        else:
            task = AppliedTaskView.from_dict(_task)

        my_task_application_view = cls(
            application=application,
            task=task,
        )

        my_task_application_view.additional_properties = d
        return my_task_application_view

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
