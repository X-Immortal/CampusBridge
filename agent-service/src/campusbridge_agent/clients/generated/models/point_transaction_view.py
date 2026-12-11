from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.point_transaction_view_biz_type import PointTransactionViewBizType
from ..models.point_transaction_view_type import PointTransactionViewType
from ..types import UNSET, Unset

T = TypeVar("T", bound="PointTransactionView")


@_attrs_define
class PointTransactionView:
    """
    Attributes:
        balance_after (int | Unset):
        balance_delta (int | Unset):
        biz_id (int | Unset):
        biz_type (PointTransactionViewBizType | Unset): 积分流水关联的业务类型
        created_at (datetime.datetime | Unset):
        frozen_after (int | Unset):
        frozen_delta (int | Unset):
        id (int | Unset):
        payment_order_id (int | Unset):
        remark (str | Unset):
        type_ (PointTransactionViewType | Unset):
    """

    balance_after: int | Unset = UNSET
    balance_delta: int | Unset = UNSET
    biz_id: int | Unset = UNSET
    biz_type: PointTransactionViewBizType | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    frozen_after: int | Unset = UNSET
    frozen_delta: int | Unset = UNSET
    id: int | Unset = UNSET
    payment_order_id: int | Unset = UNSET
    remark: str | Unset = UNSET
    type_: PointTransactionViewType | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        balance_after = self.balance_after

        balance_delta = self.balance_delta

        biz_id = self.biz_id

        biz_type: str | Unset = UNSET
        if not isinstance(self.biz_type, Unset):
            biz_type = self.biz_type.value

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        frozen_after = self.frozen_after

        frozen_delta = self.frozen_delta

        id = self.id

        payment_order_id = self.payment_order_id

        remark = self.remark

        type_: str | Unset = UNSET
        if not isinstance(self.type_, Unset):
            type_ = self.type_.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if balance_after is not UNSET:
            field_dict["balanceAfter"] = balance_after
        if balance_delta is not UNSET:
            field_dict["balanceDelta"] = balance_delta
        if biz_id is not UNSET:
            field_dict["bizId"] = biz_id
        if biz_type is not UNSET:
            field_dict["bizType"] = biz_type
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if frozen_after is not UNSET:
            field_dict["frozenAfter"] = frozen_after
        if frozen_delta is not UNSET:
            field_dict["frozenDelta"] = frozen_delta
        if id is not UNSET:
            field_dict["id"] = id
        if payment_order_id is not UNSET:
            field_dict["paymentOrderId"] = payment_order_id
        if remark is not UNSET:
            field_dict["remark"] = remark
        if type_ is not UNSET:
            field_dict["type"] = type_

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        balance_after = d.pop("balanceAfter", UNSET)

        balance_delta = d.pop("balanceDelta", UNSET)

        biz_id = d.pop("bizId", UNSET)

        _biz_type = d.pop("bizType", UNSET)
        biz_type: PointTransactionViewBizType | Unset
        if isinstance(_biz_type, Unset):
            biz_type = UNSET
        else:
            biz_type = PointTransactionViewBizType(_biz_type)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        frozen_after = d.pop("frozenAfter", UNSET)

        frozen_delta = d.pop("frozenDelta", UNSET)

        id = d.pop("id", UNSET)

        payment_order_id = d.pop("paymentOrderId", UNSET)

        remark = d.pop("remark", UNSET)

        _type_ = d.pop("type", UNSET)
        type_: PointTransactionViewType | Unset
        if isinstance(_type_, Unset):
            type_ = UNSET
        else:
            type_ = PointTransactionViewType(_type_)

        point_transaction_view = cls(
            balance_after=balance_after,
            balance_delta=balance_delta,
            biz_id=biz_id,
            biz_type=biz_type,
            created_at=created_at,
            frozen_after=frozen_after,
            frozen_delta=frozen_delta,
            id=id,
            payment_order_id=payment_order_id,
            remark=remark,
            type_=type_,
        )

        point_transaction_view.additional_properties = d
        return point_transaction_view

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
