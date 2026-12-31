from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.api_response_paged_result_task_overview_item_code import (
    ApiResponsePagedResultTaskOverviewItemCode,
)

if TYPE_CHECKING:
    from ..models.paged_result_task_overview_item import PagedResultTaskOverviewItem
    from ..models.response_meta import ResponseMeta


T = TypeVar("T", bound="ApiResponsePagedResultTaskOverviewItem")


@_attrs_define
class ApiResponsePagedResultTaskOverviewItem:
    """接口成功响应

    Attributes:
        code (ApiResponsePagedResultTaskOverviewItemCode):
        data (PagedResultTaskOverviewItem): 按页返回的查询结果
        message (str):
        meta (ResponseMeta):
    """

    code: ApiResponsePagedResultTaskOverviewItemCode
    data: PagedResultTaskOverviewItem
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
        from ..models.paged_result_task_overview_item import PagedResultTaskOverviewItem
        from ..models.response_meta import ResponseMeta

        d = dict(src_dict)
        code = ApiResponsePagedResultTaskOverviewItemCode(d.pop("code"))

        data = PagedResultTaskOverviewItem.from_dict(d.pop("data"))

        message = d.pop("message")

        meta = ResponseMeta.from_dict(d.pop("meta"))

        api_response_paged_result_task_overview_item = cls(
            code=code,
            data=data,
            message=message,
            meta=meta,
        )

        api_response_paged_result_task_overview_item.additional_properties = d
        return api_response_paged_result_task_overview_item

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
