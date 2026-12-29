"""Derive the client catalog and the model's component reference from A2UI types."""

from enum import StrEnum
from typing import Annotated, get_args

from a2ui.core.basic_catalog.v0_9 import BasicCatalog
from a2ui.core.catalog.components import ModelComponentApi
from a2ui.core.catalog.functions import FunctionImplementation
from pydantic import TypeAdapter, WithJsonSchema
from pydantic.json_schema import JsonSchemaValue

from campusbridge_agent.schemas import Identifier
from campusbridge_agent.ui.components import (
    BasicComponent,
    BusinessComponent,
    Component,
    ComponentList,
    NavigateNative,
    Toggle,
)


class CatalogId(StrEnum):
    CAMPUS = "https://campusbridge.local/a2ui/v0_9/campus_catalog.json"


def component_name(model: type) -> str:
    return get_args(model.model_fields["component"].annotation)[0]


CAMPUS = BasicCatalog().derive(
    catalog_id=CatalogId.CAMPUS.value,
    components=[
        *(component_name(model) for model in get_args(BasicComponent)),
        *(ModelComponentApi(model) for model in get_args(BusinessComponent)),
    ],
    functions=[
        FunctionImplementation(
            name=model.model_json_schema()["properties"]["call"]["const"],
            schema=model.model_json_schema(),
            return_type="void",
            requires_user_activation=True,
        )
        for model in (Toggle, NavigateNative)
    ],
)


def client_catalog() -> JsonSchemaValue:
    return CAMPUS.to_json()


AGENT_SCHEMA = TypeAdapter(Component).json_schema()


def _type_hint(field: JsonSchemaValue) -> str:
    if "$ref" in field:
        return field["$ref"].rsplit("/", 1)[1]
    if "const" in field:
        return field["const"]
    if "items" in field:
        return f"[{_type_hint(field['items'])}]"
    if isinstance(field.get("type"), str):
        return field["type"]
    if "enum" in field:
        return "|".join(map(str, field["enum"]))
    options = field.get("anyOf") or field.get("oneOf") or field.get("allOf")
    if not options:
        return "JSON"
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
    Component,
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
