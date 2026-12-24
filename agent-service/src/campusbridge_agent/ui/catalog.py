import json
import re
from copy import deepcopy
from enum import StrEnum
from pathlib import Path
from typing import Annotated, Literal, Self

from ag_ui.core import ActivitySnapshotEvent
from ag_ui_langgraph import A2UI_OPERATIONS_KEY
from jsonpointer import JsonPointerException, resolve_pointer, set_pointer
from pydantic import (
    BaseModel,
    ConfigDict,
    Field,
    JsonValue,
    StringConstraints,
    TypeAdapter,
    model_validator,
)

from campusbridge_agent.schemas import ApiInput


class CatalogId(StrEnum):
    CAMPUS = "https://campusbridge.local/a2ui/v0_9/campus_catalog.json"


CATALOG_ID = CatalogId.CAMPUS
Identifier = Annotated[str, StringConstraints(pattern=r"^[A-Za-z0-9_-]{1,80}$")]
IDENTIFIER = TypeAdapter(Identifier)
CHILDREN = TypeAdapter(list[Identifier])
POINTER = re.compile(r"^(?:/(?:[^~]|~[01])*)?$")
PROPERTY_TYPES = {
    "integer": (int,),
    "number": (int, float),
    "string": (str,),
    "boolean": (bool,),
    "array": (list,),
    "object": (dict,),
}
CATALOG = json.loads(Path(__file__).with_name("campus_catalog.json").read_text(encoding="utf-8"))


def check_action(action: JsonValue) -> None:
    if not isinstance(action, dict) or len(action) != 1:
        raise ValueError("Invalid A2UI action")
    if "event" in action:
        event = action["event"]
        if (
            not isinstance(event, dict)
            or not isinstance(event.get("context", {}), dict)
            or set(event) - {"name", "context"}
        ):
            raise ValueError("Invalid A2UI event action")
        IDENTIFIER.validate_python(event.get("name"))
    elif "functionCall" in action:
        function = action["functionCall"]
        if (
            not isinstance(function, dict)
            or not isinstance(function.get("call"), str)
            or function["call"] not in CATALOG["functions"]
        ):
            raise ValueError("Unknown local A2UI function")
        args = function.get("args", {})
        if not isinstance(args, dict):
            raise ValueError("Invalid local A2UI function arguments")
        if (
            function["call"] == "navigateNative"
            and args.get("page") not in CATALOG["functions"]["navigateNative"]["pages"]
        ):
            raise ValueError("Unknown CampusBridge destination")
    else:
        raise ValueError("A2UI action is outside the supported catalog")


class Component(BaseModel):
    model_config = ConfigDict(extra="allow")
    __pydantic_extra__: dict[str, JsonValue] = Field(init=False)  # pyright: ignore[reportIncompatibleVariableOverride]

    id: Identifier
    component: str

    @model_validator(mode="after")
    def check_catalog(self) -> Self:
        schema = CATALOG["components"].get(self.component)
        if schema is None:
            raise ValueError("Component is outside the CampusBridge catalog")
        props = self.model_extra or {}
        if (
            props.keys() - set(schema["properties"])
            or set(schema.get("required", [])) - props.keys()
        ):
            raise ValueError("Component properties do not match the CampusBridge catalog")
        if "child" in props:
            IDENTIFIER.validate_python(props["child"])
        if "children" in props:
            CHILDREN.validate_python(props["children"])
        for name, value in props.items():
            if isinstance(value, dict) and "path" in value:
                if (
                    set(value) != {"path"}
                    or not isinstance(value["path"], str)
                    or not POINTER.fullmatch(value["path"])
                ):
                    raise ValueError("Invalid data-model binding")
            else:
                self.check_value(name, value)
        if self.component == "Button":
            check_action(props["action"])
        return self

    def check_value(self, name: str, value: JsonValue) -> None:
        schema = CATALOG["components"][self.component]
        if value is None:
            if name in schema.get("required", []):
                raise ValueError("A required component property cannot be null")
            return
        kind = schema.get("types", {}).get(name)
        if kind and type(value) not in PROPERTY_TYPES[kind]:
            raise ValueError("Component property has the wrong type")

    def validate_bindings(self, data_model: dict[str, JsonValue]) -> None:
        for name, value in (self.model_extra or {}).items():
            if isinstance(value, dict) and "path" in value:
                try:
                    bound = resolve_pointer(data_model, value["path"])
                except JsonPointerException as exc:
                    raise ValueError("Unresolved data-model binding") from exc
                self.check_value(name, bound)


class SurfaceRef(ApiInput):
    surfaceId: Identifier


class Surface(SurfaceRef):
    catalogId: CatalogId = CATALOG_ID


class ComponentUpdate(SurfaceRef):
    components: Annotated[list[Component], Field(min_length=1, max_length=50)]

    @model_validator(mode="after")
    def check_ids(self) -> Self:
        keys = {item.id for item in self.components}
        if len(keys) != len(self.components):
            raise ValueError("Duplicate A2UI component id")
        return self


class DataUpdate(SurfaceRef):
    path: str = Field(max_length=300)
    value: JsonValue

    @model_validator(mode="after")
    def check_path(self) -> Self:
        if not POINTER.fullmatch(self.path):
            raise ValueError("Expected an A2UI JSON Pointer")
        return self


class Create(ApiInput):
    version: Literal["v0.9"] = "v0.9"
    createSurface: Surface


class Components(ApiInput):
    version: Literal["v0.9"] = "v0.9"
    updateComponents: ComponentUpdate


class Data(ApiInput):
    version: Literal["v0.9"] = "v0.9"
    updateDataModel: DataUpdate


class Delete(ApiInput):
    version: Literal["v0.9"] = "v0.9"
    deleteSurface: SurfaceRef


type Operation = Create | Components | Data | Delete
Operations = TypeAdapter(list[Operation])


def surface_operations(surface_id: str, components: list[dict], data_model: dict) -> list[dict]:
    """Validate a complete surface and the references in its adjacency list."""
    update = ComponentUpdate(
        surfaceId=surface_id, components=[Component.model_validate(item) for item in components]
    )
    adjacency = {}
    for component in update.components:
        component.validate_bindings(data_model)
        props = component.model_extra or {}
        adjacency[component.id] = [
            *props.get("children", []),
            *([props["child"]] if "child" in props else []),
        ]
    if "root" not in adjacency or any(
        child not in adjacency for children in adjacency.values() for child in children
    ):
        raise ValueError("A2UI surface references a missing component")
    visiting: set[str] = set()
    visited: set[str] = set()

    def visit(node: str) -> None:
        if node in visiting:
            raise ValueError("A2UI component tree contains a cycle")
        if node in visited:
            return
        visiting.add(node)
        for child in adjacency[node]:
            visit(child)
        visiting.remove(node)
        visited.add(node)

    visit("root")
    if visited != adjacency.keys():
        raise ValueError("A2UI component is disconnected from the root")
    return [
        Create(createSurface=Surface(surfaceId=surface_id)).model_dump(mode="json"),
        Components(updateComponents=update).model_dump(mode="json"),
        patch_operation(surface_id, "", data_model),
    ]


def compact_surface(
    surface_id: str, operations: list[dict], *, replacement: list[dict] | None = None
) -> list[dict]:
    """Materialize A2UI component and data updates as one complete surface."""
    data = {}
    components = []
    for operation in operations:
        if update := operation.get("updateComponents"):
            components = update["components"]
        elif update := operation.get("updateDataModel"):
            if update["path"]:
                try:
                    set_pointer(data, update["path"], update["value"])
                except (JsonPointerException, IndexError, KeyError, TypeError) as exc:
                    raise ValueError("Invalid data-model update") from exc
            else:
                data = deepcopy(update["value"])
    if not isinstance(data, dict):
        raise ValueError("Surface data model must be an object")
    return surface_operations(surface_id, components if replacement is None else replacement, data)


def patch_operation(surface_id: str, path: str, value: JsonValue) -> dict:
    return Data(
        updateDataModel=DataUpdate(surfaceId=surface_id, path=path, value=value)
    ).model_dump(mode="json")


def activity(surface_id: str, operations: list[dict]) -> ActivitySnapshotEvent:
    validated = Operations.validate_python(operations)
    return ActivitySnapshotEvent(
        message_id=surface_id,
        activity_type="a2ui-surface",
        content={A2UI_OPERATIONS_KEY: Operations.dump_python(validated, mode="json")},
    )
