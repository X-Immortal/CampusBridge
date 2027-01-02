from __future__ import annotations

import datetime
from collections.abc import Mapping
from typing import Any, Self, TypeVar, cast
from uuid import UUID

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.admin_user_view_role import AdminUserViewRole

T = TypeVar("T", bound="AdminUserView")


@_attrs_define
class AdminUserView:
    """
    Attributes:
        avatar_url (None | str):
        created_at (datetime.datetime):
        disabled_reason (None | str):
        disabled_until (datetime.datetime | None):
        email (str):
        enabled (bool):
        nickname (None | str):
        role (AdminUserViewRole):
        user_id (UUID):
        verified (bool):
    """

    avatar_url: None | str
    created_at: datetime.datetime
    disabled_reason: None | str
    disabled_until: datetime.datetime | None
    email: str
    enabled: bool
    nickname: None | str
    role: AdminUserViewRole
    user_id: UUID
    verified: bool
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        avatar_url: None | str
        avatar_url = self.avatar_url

        created_at = self.created_at.isoformat()

        disabled_reason: None | str
        disabled_reason = self.disabled_reason

        disabled_until: None | str
        if isinstance(self.disabled_until, datetime.datetime):
            disabled_until = self.disabled_until.isoformat()
        else:
            disabled_until = self.disabled_until

        email = self.email

        enabled = self.enabled

        nickname: None | str
        nickname = self.nickname

        role = self.role.value

        user_id = str(self.user_id)

        verified = self.verified

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "avatarUrl": avatar_url,
                "createdAt": created_at,
                "disabledReason": disabled_reason,
                "disabledUntil": disabled_until,
                "email": email,
                "enabled": enabled,
                "nickname": nickname,
                "role": role,
                "userId": user_id,
                "verified": verified,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)

        def _parse_avatar_url(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        avatar_url = _parse_avatar_url(d.pop("avatarUrl"))

        created_at = datetime.datetime.fromisoformat(d.pop("createdAt"))

        def _parse_disabled_reason(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        disabled_reason = _parse_disabled_reason(d.pop("disabledReason"))

        def _parse_disabled_until(data: object) -> datetime.datetime | None:
            if data is None:
                return data
            try:
                if not isinstance(data, str):
                    raise TypeError()
                disabled_until_type_0 = datetime.datetime.fromisoformat(data)

                return disabled_until_type_0
            except (TypeError, ValueError, AttributeError, KeyError):
                pass
            return cast(datetime.datetime | None, data)

        disabled_until = _parse_disabled_until(d.pop("disabledUntil"))

        email = d.pop("email")

        enabled = d.pop("enabled")

        def _parse_nickname(data: object) -> None | str:
            if data is None:
                return data
            return cast(None | str, data)

        nickname = _parse_nickname(d.pop("nickname"))

        role = AdminUserViewRole(d.pop("role"))

        user_id = UUID(d.pop("userId"))

        verified = d.pop("verified")

        admin_user_view = cls(
            avatar_url=avatar_url,
            created_at=created_at,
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
