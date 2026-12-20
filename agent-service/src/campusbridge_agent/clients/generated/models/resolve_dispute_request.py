from __future__ import annotations

from collections.abc import Mapping
from typing import Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..models.resolve_dispute_request_ruling import ResolveDisputeRequestRuling

T = TypeVar("T", bound="ResolveDisputeRequest")


@_attrs_define
class ResolveDisputeRequest:
    """履约争议的裁决与理由

    Attributes:
        latest_evidence_id (int):
        note (str):
        ruling (ResolveDisputeRequestRuling): 履约争议裁决结果
    """

    latest_evidence_id: int
    note: str
    ruling: ResolveDisputeRequestRuling
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        latest_evidence_id = self.latest_evidence_id

        note = self.note

        ruling = self.ruling.value

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "latestEvidenceId": latest_evidence_id,
                "note": note,
                "ruling": ruling,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        d = dict(src_dict)
        latest_evidence_id = d.pop("latestEvidenceId")

        note = d.pop("note")

        ruling = ResolveDisputeRequestRuling(d.pop("ruling"))

        resolve_dispute_request = cls(
            latest_evidence_id=latest_evidence_id,
            note=note,
            ruling=ruling,
        )

        resolve_dispute_request.additional_properties = d
        return resolve_dispute_request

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
