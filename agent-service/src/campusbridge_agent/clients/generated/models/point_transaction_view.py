from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.point_biz_type import PointBizType
from ..models.point_transaction_view_type import PointTransactionViewType

T = TypeVar("T", bound="PointTransactionView")


@_attrs_define
class PointTransactionView:
    """
    Attributes:
        balance_after (int):
        balance_delta (int):
        biz_id (None | UUID):
        biz_type (None | PointBizType):
        created_at (datetime.datetime):
        frozen_after (int):
        frozen_delta (int):
        id (UUID):
        payment_order_id (None | UUID):
        remark (str):
        type_ (PointTransactionViewType):
    """

    balance_after: int
    balance_delta: int
    biz_id: None | UUID
    biz_type: None | PointBizType
    created_at: datetime.datetime
    frozen_after: int
    frozen_delta: int
    id: UUID
    payment_order_id: None | UUID
    remark: str
    type_: PointTransactionViewType
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        balance_after = self.balance_after

        balance_delta = self.balance_delta

        biz_id: None | str
        if isinstance(self.biz_id, UUID):
            biz_id = str(self.biz_id)
        else:
            biz_id = self.biz_id

        biz_type: None | str
        if isinstance(self.biz_type, PointBizType):
            biz_type = self.biz_type.value
        else:
            biz_type = self.biz_type

        created_at = self.created_at.isoformat()

        frozen_after = self.frozen_after

        frozen_delta = self.frozen_delta

        id = str(self.id)

        payment_order_id: None | str
        if isinstance(self.payment_order_id, UUID):
            payment_order_id = str(self.payment_order_id)
        else:
            payment_order_id = self.payment_order_id

        remark = self.remark

        type_ = self.type_.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "balanceAfter": balance_after,
                "balanceDelta": balance_delta,
                "bizId": biz_id,
                "bizType": biz_type,
                "createdAt": created_at,
                "frozenAfter": frozen_after,
                "frozenDelta": frozen_delta,
                "id": id,
                "paymentOrderId": payment_order_id,
                "remark": remark,
                "type": type_,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        balance_after = d.pop("balanceAfter")

        balance_delta = d.pop("balanceDelta")

        def _parse_biz_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                biz_id_type_0 = UUID(data)

                return biz_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        biz_id = _parse_biz_id(d.pop("bizId"))

        def _parse_biz_type(data: object) -> None | PointBizType:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                biz_type_type_0 = PointBizType(data)

                return biz_type_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | PointBizType, data)

        biz_type = _parse_biz_type(d.pop("bizType"))

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        frozen_after = d.pop("frozenAfter")

        frozen_delta = d.pop("frozenDelta")

        id = UUID(d.pop("id"))

        def _parse_payment_order_id(data: object) -> None | UUID:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                payment_order_id_type_0 = UUID(data)

                return payment_order_id_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(None | UUID, data)

        payment_order_id = _parse_payment_order_id(d.pop("paymentOrderId"))

        remark = d.pop("remark")

        type_ = PointTransactionViewType(d.pop("type"))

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
