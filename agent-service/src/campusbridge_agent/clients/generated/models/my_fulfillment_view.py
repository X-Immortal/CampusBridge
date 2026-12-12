from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.my_fulfillment_view_my_role import MyFulfillmentViewMyRole
from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.fulfillment_view import FulfillmentView
    from ..models.public_task_summary import PublicTaskSummary


T = TypeVar("T", bound="MyFulfillmentView")


@_attrs_define
class MyFulfillmentView:
    """
    Attributes:
        confirmation_timeout_reminded_at (datetime.datetime | Unset):
        fulfillment (FulfillmentView | Unset):
        my_role (MyFulfillmentViewMyRole | Unset):
        peer_name (str | Unset):
        submitted_at (datetime.datetime | Unset):
        task (PublicTaskSummary | Unset): 公开主页上的任务摘要
    """

    confirmation_timeout_reminded_at: datetime.datetime | Unset = UNSET
    fulfillment: FulfillmentView | Unset = UNSET
    my_role: MyFulfillmentViewMyRole | Unset = UNSET
    peer_name: str | Unset = UNSET
    submitted_at: datetime.datetime | Unset = UNSET
    task: PublicTaskSummary | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        confirmation_timeout_reminded_at: str | Unset = UNSET
        if not isinstance(self.confirmation_timeout_reminded_at, Unset):
            confirmation_timeout_reminded_at = (
                self.confirmation_timeout_reminded_at.isoformat()
            )

        fulfillment: dict[str, Any] | Unset = UNSET
        if not isinstance(self.fulfillment, Unset):
            fulfillment = self.fulfillment.to_dict()

        my_role: str | Unset = UNSET
        if not isinstance(self.my_role, Unset):
            my_role = self.my_role.value

        peer_name = self.peer_name

        submitted_at: str | Unset = UNSET
        if not isinstance(self.submitted_at, Unset):
            submitted_at = self.submitted_at.isoformat()

        task: dict[str, Any] | Unset = UNSET
        if not isinstance(self.task, Unset):
            task = self.task.to_dict()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if confirmation_timeout_reminded_at is not UNSET:
            field_dict["confirmationTimeoutRemindedAt"] = (
                confirmation_timeout_reminded_at
            )
        if fulfillment is not UNSET:
            field_dict["fulfillment"] = fulfillment
        if my_role is not UNSET:
            field_dict["myRole"] = my_role
        if peer_name is not UNSET:
            field_dict["peerName"] = peer_name
        if submitted_at is not UNSET:
            field_dict["submittedAt"] = submitted_at
        if task is not UNSET:
            field_dict["task"] = task

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.fulfillment_view import FulfillmentView
        from ..models.public_task_summary import PublicTaskSummary

        d = dict(src_dict)
        _confirmation_timeout_reminded_at = d.pop(
            "confirmationTimeoutRemindedAt", UNSET
        )
        confirmation_timeout_reminded_at: datetime.datetime | Unset
        if isinstance(_confirmation_timeout_reminded_at, Unset):
            confirmation_timeout_reminded_at = UNSET
        else:
            confirmation_timeout_reminded_at = datetime.datetime.fromisoformat(
                _confirmation_timeout_reminded_at
            )

        _fulfillment = d.pop("fulfillment", UNSET)
        fulfillment: FulfillmentView | Unset
        if isinstance(_fulfillment, Unset):
            fulfillment = UNSET
        else:
            fulfillment = FulfillmentView.from_dict(_fulfillment)

        _my_role = d.pop("myRole", UNSET)
        my_role: MyFulfillmentViewMyRole | Unset
        if isinstance(_my_role, Unset):
            my_role = UNSET
        else:
            my_role = MyFulfillmentViewMyRole(_my_role)

        peer_name = d.pop("peerName", UNSET)

        _submitted_at = d.pop("submittedAt", UNSET)
        submitted_at: datetime.datetime | Unset
        if isinstance(_submitted_at, Unset):
            submitted_at = UNSET
        else:
            submitted_at = datetime.datetime.fromisoformat(_submitted_at)

        _task = d.pop("task", UNSET)
        task: PublicTaskSummary | Unset
        if isinstance(_task, Unset):
            task = UNSET
        else:
            task = PublicTaskSummary.from_dict(_task)

        my_fulfillment_view = cls(
            confirmation_timeout_reminded_at=confirmation_timeout_reminded_at,
            fulfillment=fulfillment,
            my_role=my_role,
            peer_name=peer_name,
            submitted_at=submitted_at,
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
