from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ...responses import response_fields
from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.paged_result_my_task_application_view import (
        PagedResultMyTaskApplicationView,
    )
    from ..models.response_meta import ResponseMeta


T = TypeVar("T", bound="ApiResponsePagedResultMyTaskApplicationView")


@_attrs_define
class ApiResponsePagedResultMyTaskApplicationView:
    """接口成功响应

    Attributes:
        code (str | Unset):
        data (PagedResultMyTaskApplicationView | Unset): 按页返回的查询结果
        message (str | Unset):
        meta (ResponseMeta | Unset):
    """

    code: str | Unset = UNSET
    data: PagedResultMyTaskApplicationView | Unset = UNSET
    message: str | Unset = UNSET
    meta: ResponseMeta | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        code = self.code

        data: dict[str, Any] | Unset = UNSET
        if not isinstance(self.data, Unset):
            data = self.data.to_dict()

        message = self.message

        meta: dict[str, Any] | Unset = UNSET
        if not isinstance(self.meta, Unset):
            meta = self.meta.to_dict()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if code is not UNSET:
            field_dict["code"] = code
        if data is not UNSET:
            field_dict["data"] = data
        if message is not UNSET:
            field_dict["message"] = message
        if meta is not UNSET:
            field_dict["meta"] = meta

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.paged_result_my_task_application_view import (
            PagedResultMyTaskApplicationView,
        )
        from ..models.response_meta import ResponseMeta

        d = response_fields(src_dict)
        code = d.pop("code", UNSET)

        _data = d.pop("data", UNSET)
        data: PagedResultMyTaskApplicationView | Unset
        if isinstance(_data, Unset):
            data = UNSET
        else:
            data = PagedResultMyTaskApplicationView.from_dict(_data)

        message = d.pop("message", UNSET)

        _meta = d.pop("meta", UNSET)
        meta: ResponseMeta | Unset
        if isinstance(_meta, Unset):
            meta = UNSET
        else:
            meta = ResponseMeta.from_dict(_meta)

        api_response_paged_result_my_task_application_view = cls(
            code=code,
            data=data,
            message=message,
            meta=meta,
        )

        api_response_paged_result_my_task_application_view.additional_properties = d
        return api_response_paged_result_my_task_application_view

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
