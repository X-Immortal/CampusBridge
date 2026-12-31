from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.api_response_list_my_task_application_view_code import (
    ApiResponseListMyTaskApplicationViewCode,
)

if TYPE_CHECKING:
    from ..models.my_task_application_view import MyTaskApplicationView
    from ..models.response_meta import ResponseMeta


T = TypeVar("T", bound="ApiResponseListMyTaskApplicationView")


@_attrs_define
class ApiResponseListMyTaskApplicationView:
    """接口成功响应

    Attributes:
        code (ApiResponseListMyTaskApplicationViewCode):
        data (list[MyTaskApplicationView]):
        message (str):
        meta (ResponseMeta):
    """

    code: ApiResponseListMyTaskApplicationViewCode
    data: list[MyTaskApplicationView]
    message: str
    meta: ResponseMeta
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        code = self.code.value

        data = []
        for data_item_data in self.data:
            data_item = data_item_data.to_dict()
            data.append(data_item)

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
        from ..models.my_task_application_view import MyTaskApplicationView
        from ..models.response_meta import ResponseMeta

        d = dict(src_dict)
        code = ApiResponseListMyTaskApplicationViewCode(d.pop("code"))

        data = []
        _data = d.pop("data")
        for data_item_data in _data:
            data_item = MyTaskApplicationView.from_dict(data_item_data)

            data.append(data_item)

        message = d.pop("message")

        meta = ResponseMeta.from_dict(d.pop("meta"))

        api_response_list_my_task_application_view = cls(
            code=code,
            data=data,
            message=message,
            meta=meta,
        )

        api_response_list_my_task_application_view.additional_properties = d
        return api_response_list_my_task_application_view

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
