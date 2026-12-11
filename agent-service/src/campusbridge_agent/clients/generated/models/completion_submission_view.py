from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

from ..types import UNSET, Unset

if TYPE_CHECKING:
    from ..models.completion_proof_view import CompletionProofView
    from ..models.file_view import FileView


T = TypeVar("T", bound="CompletionSubmissionView")


@_attrs_define
class CompletionSubmissionView:
    """
    Attributes:
        attachments (list[FileView] | Unset):
        proof (CompletionProofView | Unset):
    """

    attachments: list[FileView] | Unset = UNSET
    proof: CompletionProofView | Unset = UNSET
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        attachments: list[dict[str, Any]] | Unset = UNSET
        if not isinstance(self.attachments, Unset):
            attachments = []
            for attachments_item_data in self.attachments:
                attachments_item = attachments_item_data.to_dict()
                attachments.append(attachments_item)

        proof: dict[str, Any] | Unset = UNSET
        if not isinstance(self.proof, Unset):
            proof = self.proof.to_dict()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update({})
        if attachments is not UNSET:
            field_dict["attachments"] = attachments
        if proof is not UNSET:
            field_dict["proof"] = proof

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.completion_proof_view import CompletionProofView
        from ..models.file_view import FileView

        d = dict(src_dict)
        _attachments = d.pop("attachments", UNSET)
        attachments: list[FileView] | Unset = UNSET
        if _attachments is not UNSET:
            attachments = []
            for attachments_item_data in _attachments:
                attachments_item = FileView.from_dict(attachments_item_data)

                attachments.append(attachments_item)

        _proof = d.pop("proof", UNSET)
        proof: CompletionProofView | Unset
        if isinstance(_proof, Unset):
            proof = UNSET
        else:
            proof = CompletionProofView.from_dict(_proof)

        completion_submission_view = cls(
            attachments=attachments,
            proof=proof,
        )

        completion_submission_view.additional_properties = d
        return completion_submission_view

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
