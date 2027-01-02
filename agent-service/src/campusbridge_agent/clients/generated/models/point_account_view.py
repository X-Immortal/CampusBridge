from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

T = TypeVar("T", bound="PointAccountView")


@_attrs_define
class PointAccountView:
    """
    Attributes:
        balance (int):
        checked_in_today (bool):
        frozen_balance (int):
        recent_check_in_dates (list[datetime.date]): 最近 7 天内已签到的日期，倒序
        user_id (UUID):
    """

    balance: int
    checked_in_today: bool
    frozen_balance: int
    recent_check_in_dates: list[datetime.date]
    user_id: UUID
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        balance = self.balance

        checked_in_today = self.checked_in_today

        frozen_balance = self.frozen_balance

        recent_check_in_dates = []
        for recent_check_in_dates_item_data in self.recent_check_in_dates:
            recent_check_in_dates_item = recent_check_in_dates_item_data.isoformat()
            recent_check_in_dates.append(recent_check_in_dates_item)

        user_id = str(self.user_id)

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "balance": balance,
                "checkedInToday": checked_in_today,
                "frozenBalance": frozen_balance,
                "recentCheckInDates": recent_check_in_dates,
                "userId": user_id,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        balance = d.pop("balance")

        checked_in_today = d.pop("checkedInToday")

        frozen_balance = d.pop("frozenBalance")

        recent_check_in_dates = []
        _recent_check_in_dates = d.pop("recentCheckInDates")
        for recent_check_in_dates_item_data in _recent_check_in_dates:
            recent_check_in_dates_item = datetime.date.fromisoformat(
                recent_check_in_dates_item_data
            )

            recent_check_in_dates.append(recent_check_in_dates_item)

        user_id = UUID(d.pop("userId"))

        point_account_view = cls(
            balance=balance,
            checked_in_today=checked_in_today,
            frozen_balance=frozen_balance,
            recent_check_in_dates=recent_check_in_dates,
            user_id=user_id,
        )

        point_account_view.additional_properties = d
        return point_account_view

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
