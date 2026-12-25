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

from campusbridge_agent.schemas import ApiInput, JsonObject, PositiveId
from campusbridge_agent.ui.records import APPLICANTS, TASK_ENUMS, DraftEditorFields


class CatalogId(StrEnum):
    CAMPUS = "https://campusbridge.local/a2ui/v0_9/campus_catalog.json"


CATALOG_ID = CatalogId.CAMPUS
Identifier = Annotated[str, StringConstraints(pattern=r"^[A-Za-z0-9_-]{1,80}$")]
IDENTIFIER = TypeAdapter(Identifier)
CHILDREN = TypeAdapter(list[Identifier])
POSITIVE_ID = TypeAdapter(PositiveId)
FIELD_NAMES = TypeAdapter(list[str])
REFERENCE_FIELDS = {"taskId", "termsVersion", "draftId", "draftVersion", "proofId", "userId"}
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


def check_property(component: str, name: str, value: JsonValue) -> None:
    schema = CATALOG["components"][component]
    if value is None:
        if name in schema.get("required", []):
            raise ValueError("A required component property cannot be null")
        return
    if name in REFERENCE_FIELDS:
        POSITIVE_ID.validate_python(value)
    elif type(value) not in PROPERTY_TYPES[schema["types"][name]]:
        raise ValueError("Component property has the wrong type")

    if component in {"TaskCard", "FulfillmentTracker"} and name in TASK_ENUMS:
        TASK_ENUMS[name](value)
    elif name == "missingRequiredFields":
        FIELD_NAMES.validate_python(value)
    elif name == "fields":
        DraftEditorFields.model_validate(value)
    elif name == "applicants":
        APPLICANTS.validate_python(value)
    elif name == "actions" and isinstance(value, list):
        for action in value:
            check_action(action)
    elif name == "items" and isinstance(value, list):
        for row in value:
            check_task_row(row)


def check_task_row(row: JsonValue) -> None:
    if not isinstance(row, dict):
        raise ValueError("Invalid task list item")
    # Task tools return id, while a projected TaskCard uses taskId.
    if "id" in row:
        task_id = POSITIVE_ID.validate_python(row["id"])
        if "taskId" in row and row["taskId"] != task_id:
            raise ValueError("Inconsistent task list identifiers")
        row = {"taskId": task_id, **row}
    for field in CATALOG["components"]["TaskCard"]["properties"]:
        check_property("TaskCard", field, row.get(field))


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
                check_property(self.component, name, value)
        if self.component == "Button":
            check_action(props["action"])
        return self

    def validate_bindings(self, data_model: JsonObject) -> None:
        for name, value in (self.model_extra or {}).items():
            if isinstance(value, dict) and "path" in value:
                try:
                    bound = resolve_pointer(data_model, value["path"])
                except JsonPointerException as exc:
                    raise ValueError("Unresolved data-model binding") from exc
                check_property(self.component, name, bound)


class SurfaceRef(ApiInput):
    surface_id: Identifier


class Surface(SurfaceRef):
    catalog_id: CatalogId = CATALOG_ID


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


class SurfaceOperation(ApiInput):
    version: Literal["v0.9"] = "v0.9"

    def payload(self) -> JsonObject:
        return self.model_dump(mode="json", by_alias=True)


class Create(SurfaceOperation):
    create_surface: Surface


class Components(SurfaceOperation):
    update_components: ComponentUpdate


class Data(SurfaceOperation):
    update_data_model: DataUpdate


class Delete(SurfaceOperation):
    delete_surface: SurfaceRef


type Operation = Create | Components | Data | Delete
Operations = TypeAdapter(list[Operation])


def surface_operations(
    surface_id: str, components: list[JsonObject], data_model: JsonObject
) -> list[JsonObject]:
    update = ComponentUpdate.model_validate({"surface_id": surface_id, "components": components})
    return snapshot_operations(update, data_model)


def snapshot_operations(update: ComponentUpdate, data_model: JsonObject) -> list[JsonObject]:
    """Validate the bindings and the component tree against the final data."""
    surface_id = update.surface_id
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
        Create(create_surface=Surface(surface_id=surface_id)).payload(),
        Components(update_components=update).payload(),
        patch_operation(surface_id, "", data_model),
    ]


def compact_surface(
    surface_id: str, operations: list[JsonObject], *, replacement: list[JsonObject] | None = None
) -> list[JsonObject]:
    """Materialize A2UI component and data updates as one complete surface."""
    data: JsonObject = {}
    components = None
    for operation in Operations.validate_python(operations):
        if isinstance(operation, Components):
            components = operation.update_components
        elif isinstance(operation, Data):
            update = operation.update_data_model
            if update.path:
                try:
                    set_pointer(data, update.path, update.value)
                except (JsonPointerException, IndexError, KeyError, TypeError) as exc:
                    raise ValueError("Invalid data-model update") from exc
            elif isinstance(update.value, dict):
                data = deepcopy(update.value)
            else:
                raise ValueError("Surface data model must be an object")
    if replacement is not None:
        return surface_operations(surface_id, replacement, data)
    if components is None or components.surface_id != surface_id:
        raise ValueError("Missing surface components")
    return snapshot_operations(components, data)


def patch_operation(surface_id: str, path: str, value: JsonValue) -> JsonObject:
    return Data(
        update_data_model=DataUpdate(surface_id=surface_id, path=path, value=value)
    ).payload()


def activity(surface_id: str, operations: list[JsonObject]) -> ActivitySnapshotEvent:
    return ActivitySnapshotEvent(
        message_id=surface_id,
        activity_type="a2ui-surface",
        content={A2UI_OPERATIONS_KEY: operations},
    )
