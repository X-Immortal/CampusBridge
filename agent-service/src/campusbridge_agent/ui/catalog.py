"""Shared A2UI catalog for assistant tools and the native renderer."""

from typing import Annotated

from a2ui.core.basic_catalog.v0_9 import BasicCatalog
from a2ui.core.catalog.components import ModelComponentApi
from a2ui.core.catalog.functions import FunctionImplementation
from pydantic import Field, TypeAdapter, WithJsonSchema

from campusbridge_agent.schemas import Identifier, JsonObject
from campusbridge_agent.ui.components import CAMPUS_COMPONENTS, NavigateNative, Toggle

CAMPUS = BasicCatalog().derive(
    catalog_id="https://campusbridge.local/a2ui/v0_9/campus_catalog.json",
    components=[
        "Column",
        "Row",
        "Card",
        "List",
        "Tabs",
        "Divider",
        "Text",
        "Icon",
        "Image",
        "TextField",
        "CheckBox",
        "ChoicePicker",
        "DateTimeInput",
        "Slider",
        "Button",
        *(ModelComponentApi(model) for model in CAMPUS_COMPONENTS),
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


# Keep tool schemas small. The A2UI skill supplies property definitions on demand.
ToolComponent = Annotated[
    JsonObject,
    WithJsonSchema(
        {
            "type": "object",
            "properties": {
                "id": TypeAdapter(Identifier).json_schema(),
                "component": {"type": "string", "enum": list(CAMPUS.components)},
            },
            "required": ["id", "component"],
            "additionalProperties": True,
        }
    ),
]
AgentComponents = Annotated[list[ToolComponent], Field(min_length=1)]
