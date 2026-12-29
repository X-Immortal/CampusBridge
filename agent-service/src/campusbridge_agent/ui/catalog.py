"""Derive the client catalog and the model's component reference from A2UI types."""

from enum import StrEnum
from typing import Annotated

from pydantic import TypeAdapter, WithJsonSchema
from pydantic.json_schema import JsonSchemaValue

from campusbridge_agent.schemas import Identifier
from campusbridge_agent.ui.components import (
    AgentComponent,
    Component,
    ComponentList,
    NativePage,
    NavigateNative,
    Toggle,
)


class CatalogId(StrEnum):
    CAMPUS = "https://campusbridge.local/a2ui/v0_9/campus_catalog.json"


def component_catalog(schema: JsonSchemaValue) -> dict[str, JsonSchemaValue]:
    definitions = schema["$defs"]
    components = {}
    for name, ref in schema["discriminator"]["mapping"].items():
        model = definitions[ref.rsplit("/", 1)[1]]
        types = {}
        for key, field in model["properties"].items():
            if key in ("component", "id"):
                continue
            # Only the literal type belongs in the v0.9 catalog. Data bindings are implicit.
            choices = field.get("anyOf", [field])
            literal = next(
                option
                for option in choices
                if option.get("$ref") != "#/$defs/Binding" and option.get("type") != "null"
            )
            if "$ref" in literal:
                literal = definitions[literal["$ref"].rsplit("/", 1)[1]]
            types[key] = literal["type"]
        component = {"properties": list(types), "types": types}
        if required := [key for key in model["required"] if key in types]:
            component["required"] = required
        components[name] = component
    return components


def client_catalog() -> JsonSchemaValue:
    return {
        "catalogId": CatalogId.CAMPUS,
        "extends": "https://a2ui.org/specification/v0_9/basic_catalog.json",
        "functions": {
            Toggle.model_json_schema()["properties"]["call"]["const"]: {},
            NavigateNative.model_json_schema()["properties"]["call"]["const"]: {
                "pages": list(NativePage)
            },
        },
        "components": component_catalog(TypeAdapter(Component).json_schema()),
    }


AGENT_SCHEMA = TypeAdapter(AgentComponent).json_schema()


def _type_hint(field: JsonSchemaValue) -> str:
    if "$ref" in field:
        return field["$ref"].rsplit("/", 1)[1]
    if "const" in field:
        return field["const"]
    if "items" in field:
        return f"[{_type_hint(field['items'])}]"
    if "type" in field:
        return field["type"]
    options = field.get("anyOf") or field["oneOf"]
    return "|".join(_type_hint(option) for option in options if option.get("type") != "null")


def component_reference() -> str:
    """Describe component fields and nested data once, using the same aliases as the wire."""
    lines = ['A2UI 组件和数据类型（? 表示可选）。Binding 使用 {"path":"/字段"} 引用 data_model。']
    for name, model in AGENT_SCHEMA["$defs"].items():
        if "enum" in model:
            lines.append(f"{name} = {'|'.join(model['enum'])}")
        elif "properties" in model:
            props = model["properties"]
            tag = props.get("component")
            if tag:
                name = tag["const"] if "const" in tag else "|".join(tag["enum"])
            required = model.get("required", [])
            fields = [
                f"{key}{'' if key in required else '?'}:{_type_hint(field)}"
                for key, field in props.items()
                if key != "component"
            ]
            lines.append(f"{name}({', '.join(fields)})")
    return "\n".join(lines)


# LangChain inlines schema references into every tool. Supply the shared property
# definitions once in the system prompt while retaining the full execution schema.
ToolComponent = Annotated[
    AgentComponent,
    WithJsonSchema(
        {
            "type": "object",
            "properties": {
                "id": TypeAdapter(Identifier).json_schema(),
                "component": {
                    "type": "string",
                    "enum": list(AGENT_SCHEMA["discriminator"]["mapping"]),
                },
            },
            "required": ["id", "component"],
            "additionalProperties": True,
        }
    ),
]
AgentComponents = ComponentList[ToolComponent]
