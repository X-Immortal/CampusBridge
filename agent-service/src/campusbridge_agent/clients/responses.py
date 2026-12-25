from collections.abc import Mapping

from pydantic import JsonValue

from campusbridge_agent.schemas import JsonObject


def _omit_nullable_fields(value: JsonValue) -> JsonValue:
    if isinstance(value, dict):
        return {key: _omit_nullable_fields(item) for key, item in value.items() if item is not None}
    if isinstance(value, list):
        return [_omit_nullable_fields(item) for item in value]
    return value


def response_fields(envelope: Mapping[str, JsonValue]) -> JsonObject:
    """Spring may send null for optional response properties omitted by the OpenAPI models."""
    fields = dict(envelope)
    if (data := fields.pop("data", None)) is not None:
        fields["data"] = _omit_nullable_fields(data)
    return fields
