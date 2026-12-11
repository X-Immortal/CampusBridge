from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

T = TypeVar("T", bound="PointAccountView")


@_attrs_define
class PointAccountView:
    """
    Attributes:
        balance (int | Unset):
        checked_in_today (bool | Unset):
        frozen_balance (int | Unset):
        recent_check_in_dates (list[datetime.date] | Unset): 最近 7 天内已签到的日期，倒序
        streak_days (int | Unset): 截至今日的连续签到天数
        user_id (int | Unset):
    """

    balance: int | Unset = UNSET
    checked_in_today: bool | Unset = UNSET
    frozen_balance: int | Unset = UNSET
    recent_check_in_dates: list[datetime.date] | Unset = UNSET
    streak_days: int | Unset = UNSET
    user_id: int | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        balance = self.balance

        checked_in_today = self.checked_in_today

        frozen_balance = self.frozen_balance

        recent_check_in_dates: list[str] | Unset = UNSET
        if not isinstance(self.recent_check_in_dates, Unset):
            recent_check_in_dates = []
            for recent_check_in_dates_item_data in self.recent_check_in_dates:
                recent_check_in_dates_item = recent_check_in_dates_item_data.isoformat()
                recent_check_in_dates.append(recent_check_in_dates_item)

        streak_days = self.streak_days

        user_id = self.user_id

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if balance is not UNSET:
            field_dict["balance"] = balance
        if checked_in_today is not UNSET:
            field_dict["checkedInToday"] = checked_in_today
        if frozen_balance is not UNSET:
            field_dict["frozenBalance"] = frozen_balance
        if recent_check_in_dates is not UNSET:
            field_dict["recentCheckInDates"] = recent_check_in_dates
        if streak_days is not UNSET:
            field_dict["streakDays"] = streak_days
        if user_id is not UNSET:
            field_dict["userId"] = user_id

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        balance = d.pop("balance", UNSET)

        checked_in_today = d.pop("checkedInToday", UNSET)

        frozen_balance = d.pop("frozenBalance", UNSET)

        _recent_check_in_dates = d.pop("recentCheckInDates", UNSET)
        recent_check_in_dates: list[datetime.date] | Unset = UNSET
        if _recent_check_in_dates is not UNSET:
            recent_check_in_dates = []
            for recent_check_in_dates_item_data in _recent_check_in_dates:
                recent_check_in_dates_item = datetime.date.fromisoformat(
                    recent_check_in_dates_item_data
                )

                recent_check_in_dates.append(recent_check_in_dates_item)

        streak_days = d.pop("streakDays", UNSET)

        user_id = d.pop("userId", UNSET)

        point_account_view = cls(
            balance=balance,
            checked_in_today=checked_in_today,
            frozen_balance=frozen_balance,
            recent_check_in_dates=recent_check_in_dates,
            streak_days=streak_days,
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
