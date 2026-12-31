from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.api_response_verification_cancelled_view_code import (
    ApiResponseVerificationCancelledViewCode,
)

if TYPE_CHECKING:
    from ..models.response_meta import ResponseMeta
    from ..models.verification_cancelled_view import VerificationCancelledView


T = TypeVar("T", bound="ApiResponseVerificationCancelledView")


@_attrs_define
class ApiResponseVerificationCancelledView:
    """接口成功响应

    Attributes:
        code (ApiResponseVerificationCancelledViewCode):
        data (VerificationCancelledView):
        message (str):
        meta (ResponseMeta):
    """

    code: ApiResponseVerificationCancelledViewCode
    data: VerificationCancelledView
    message: str
    meta: ResponseMeta
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        code = self.code.value

        data = self.data.to_dict()

        message = self.message

        meta = self.meta.to_dict()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "code": code,
                "data": data,
                "message": message,
                "meta": meta,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.response_meta import ResponseMeta
        from ..models.verification_cancelled_view import VerificationCancelledView

        d = dict(src_dict)
        code = ApiResponseVerificationCancelledViewCode(d.pop("code"))

        data = VerificationCancelledView.from_dict(d.pop("data"))

        message = d.pop("message")

        meta = ResponseMeta.from_dict(d.pop("meta"))

        api_response_verification_cancelled_view = cls(
            code=code,
            data=data,
            message=message,
            meta=meta,
        )

        api_response_verification_cancelled_view.additional_properties = d
        return api_response_verification_cancelled_view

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
