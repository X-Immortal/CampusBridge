from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar, cast

from attrs import define as _attrs_define
from attrs import field as _attrs_field

if TYPE_CHECKING:
    from ..models.applied_task_view import AppliedTaskView
    from ..models.task_application_view import TaskApplicationView


T = TypeVar("T", bound="MyTaskApplicationView")


@_attrs_define
class MyTaskApplicationView:
    """
    Attributes:
        application (TaskApplicationView):
        task (AppliedTaskView | None):
    """

    application: TaskApplicationView
    task: AppliedTaskView | None
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        from ..models.applied_task_view import AppliedTaskView

        application = self.application.to_dict()

        task: dict[str, Any] | None
        if isinstance(self.task, AppliedTaskView):
            task = self.task.to_dict()
        else:
            task = self.task

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "application": application,
                "task": task,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.applied_task_view import AppliedTaskView
        from ..models.task_application_view import TaskApplicationView

        d = dict(src_dict)
        application = TaskApplicationView.from_dict(d.pop("application"))

        def _parse_task(data: object) -> AppliedTaskView | None:
            if data is None:
                return data
            try:
                if not isinstance(data, dict):
                    raise TypeError()
                task_type_0 = AppliedTaskView.from_dict(data)

                return task_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(AppliedTaskView | None, data)

        task = _parse_task(d.pop("task"))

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
