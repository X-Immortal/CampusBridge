from collections.abc import Mapping
from typing import Any


def _omit_nullable_fields(value: Any) -> Any:
    if isinstance(value, dict):
        return {key: _omit_nullable_fields(item) for key, item in value.items() if item is not None}
    if isinstance(value, list):
        return [_omit_nullable_fields(item) for item in value]
    return value


def response_fields(envelope: Mapping[str, Any]) -> dict[str, Any]:
    """Spring may send null for optional response properties omitted by the OpenAPI models."""
    fields = dict(envelope)
    if (data := fields.pop("data", None)) is not None:
        fields["data"] = _omit_nullable_fields(data)
    return fields
