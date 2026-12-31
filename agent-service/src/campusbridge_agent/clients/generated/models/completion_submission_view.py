from __future__ import annotations

from collections.abc import Mapping
from typing import TYPE_CHECKING, Any, Self, TypeVar

from attrs import define as _attrs_define
from attrs import field as _attrs_field

if TYPE_CHECKING:
    from ..models.completion_proof_view import CompletionProofView
    from ..models.file_view import FileView


T = TypeVar("T", bound="CompletionSubmissionView")


@_attrs_define
class CompletionSubmissionView:
    """
    Attributes:
        attachments (list[FileView]):
        proof (CompletionProofView):
    """

    attachments: list[FileView]
    proof: CompletionProofView
    additional_properties: dict[str, Any] = _attrs_field(init=False, factory=dict)

    def to_dict(self) -> dict[str, Any]:
        attachments = []
        for attachments_item_data in self.attachments:
            attachments_item = attachments_item_data.to_dict()
            attachments.append(attachments_item)

        proof = self.proof.to_dict()

        field_dict: dict[str, Any] = {}
        field_dict.update(self.additional_properties)
        field_dict.update(
            {
                "attachments": attachments,
                "proof": proof,
            }
        )

        return field_dict

    @classmethod
    def from_dict(cls, src_dict: Mapping[str, Any]) -> Self:
        from ..models.completion_proof_view import CompletionProofView
        from ..models.file_view import FileView

        d = dict(src_dict)
        attachments = []
        _attachments = d.pop("attachments")
        for attachments_item_data in _attachments:
            attachments_item = FileView.from_dict(attachments_item_data)

            attachments.append(attachments_item)

        proof = CompletionProofView.from_dict(d.pop("proof"))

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
