from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.admin_user_view_credit_level import AdminUserViewCreditLevel
from ..models.admin_user_view_role import AdminUserViewRole
from ..types import UNSET, Unset

T = TypeVar("T", bound="AdminUserView")


@_attrs_define
class AdminUserView:
    """
    Attributes:
        avatar_url (str | Unset):
        created_at (datetime.datetime | Unset):
        credit_level (AdminUserViewCreditLevel | Unset): 由信用分确定的信用档位
        credit_score (int | Unset):
        disabled_reason (str | Unset):
        disabled_until (datetime.datetime | Unset):
        email (str | Unset):
        enabled (bool | Unset):
        nickname (str | Unset):
        role (AdminUserViewRole | Unset):
        user_id (int | Unset):
        verified (bool | Unset):
    """

    avatar_url: str | Unset = UNSET
    created_at: datetime.datetime | Unset = UNSET
    credit_level: AdminUserViewCreditLevel | Unset = UNSET
    credit_score: int | Unset = UNSET
    disabled_reason: str | Unset = UNSET
    disabled_until: datetime.datetime | Unset = UNSET
    email: str | Unset = UNSET
    enabled: bool | Unset = UNSET
    nickname: str | Unset = UNSET
    role: AdminUserViewRole | Unset = UNSET
    user_id: int | Unset = UNSET
    verified: bool | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        avatar_url = self.avatar_url

        created_at: str | Unset = UNSET
        if not isinstance(self.created_at, Unset):
            created_at = self.created_at.isoformat()

        credit_level: str | Unset = UNSET
        if not isinstance(self.credit_level, Unset):
            credit_level = self.credit_level.value

        credit_score = self.credit_score

        disabled_reason = self.disabled_reason

        disabled_until: str | Unset = UNSET
        if not isinstance(self.disabled_until, Unset):
            disabled_until = self.disabled_until.isoformat()

        email = self.email

        enabled = self.enabled

        nickname = self.nickname

        role: str | Unset = UNSET
        if not isinstance(self.role, Unset):
            role = self.role.value

        user_id = self.user_id

        verified = self.verified

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if avatar_url is not UNSET:
            field_dict["avatarUrl"] = avatar_url
        if created_at is not UNSET:
            field_dict["createdAt"] = created_at
        if credit_level is not UNSET:
            field_dict["creditLevel"] = credit_level
        if credit_score is not UNSET:
            field_dict["creditScore"] = credit_score
        if disabled_reason is not UNSET:
            field_dict["disabledReason"] = disabled_reason
        if disabled_until is not UNSET:
            field_dict["disabledUntil"] = disabled_until
        if email is not UNSET:
            field_dict["email"] = email
        if enabled is not UNSET:
            field_dict["enabled"] = enabled
        if nickname is not UNSET:
            field_dict["nickname"] = nickname
        if role is not UNSET:
            field_dict["role"] = role
        if user_id is not UNSET:
            field_dict["userId"] = user_id
        if verified is not UNSET:
            field_dict["verified"] = verified

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        avatar_url = d.pop("avatarUrl", UNSET)

        _created_at = d.pop("createdAt", UNSET)
        created_at: datetime.datetime | Unset
        if isinstance(_created_at, Unset):
            created_at = UNSET
        else:
            created_at = datetime.datetime.fromisoformat(_created_at)

        _credit_level = d.pop("creditLevel", UNSET)
        credit_level: AdminUserViewCreditLevel | Unset
        if isinstance(_credit_level, Unset):
            credit_level = UNSET
        else:
            credit_level = AdminUserViewCreditLevel(_credit_level)

        credit_score = d.pop("creditScore", UNSET)

        disabled_reason = d.pop("disabledReason", UNSET)

        _disabled_until = d.pop("disabledUntil", UNSET)
        disabled_until: datetime.datetime | Unset
        if isinstance(_disabled_until, Unset):
            disabled_until = UNSET
        else:
            disabled_until = datetime.datetime.fromisoformat(_disabled_until)

        email = d.pop("email", UNSET)

        enabled = d.pop("enabled", UNSET)

        nickname = d.pop("nickname", UNSET)

        _role = d.pop("role", UNSET)
        role: AdminUserViewRole | Unset
        if isinstance(_role, Unset):
            role = UNSET
        else:
            role = AdminUserViewRole(_role)

        user_id = d.pop("userId", UNSET)

        verified = d.pop("verified", UNSET)

        admin_user_view = cls(
            avatar_url=avatar_url,
            created_at=created_at,
            credit_level=credit_level,
            credit_score=credit_score,
            disabled_reason=disabled_reason,
            disabled_until=disabled_until,
            email=email,
            enabled=enabled,
            nickname=nickname,
            role=role,
            user_id=user_id,
            verified=verified,
        )

        admin_user_view.additional_properties = d
        return admin_user_view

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
