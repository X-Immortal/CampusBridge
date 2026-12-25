from collections.abc import Sequence
from copy import deepcopy
from typing import Literal, Protocol, Self, runtime_checkable

from ag_ui.core import ActivitySnapshotEvent
from ag_ui_langgraph import A2UI_OPERATIONS_KEY
from jsonpointer import JsonPointerException, resolve_pointer, set_pointer
from pydantic import (
    JsonValue,
    TypeAdapter,
    model_validator,
)

from campusbridge_agent.schemas import ApiInput, Identifier, JsonObject
from campusbridge_agent.ui.catalog import CatalogId
from campusbridge_agent.ui.components import (
    ActionList,
    Binding,
    Button,
    Component,
    ComponentList,
    EventAction,
    Pointer,
    UserAction,
)


class SurfaceRef(ApiInput):
    surface_id: Identifier


class Surface(SurfaceRef):
    catalog_id: CatalogId


class ComponentUpdate(SurfaceRef):
    components: ComponentList[Component]

    @model_validator(mode="after")
    def check_ids(self) -> Self:
        keys = {item.id for item in self.components}
        if len(keys) != len(self.components):
            raise ValueError("Duplicate A2UI component id")
        return self


class DataUpdate(SurfaceRef):
    path: Pointer
    value: JsonValue


class SurfaceOperation(ApiInput):
    version: Literal["v0.9"] = "v0.9"

    def payload(self) -> JsonObject:
        return {
            "version": self.version,
            **self.model_dump(mode="json", by_alias=True, exclude_unset=True),
        }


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
    surface_id: str, components: Sequence[JsonObject | Component], data_model: JsonObject
) -> list[JsonObject]:
    update = ComponentUpdate.model_validate({"surface_id": surface_id, "components": components})
    return snapshot_operations(update, deepcopy(data_model))


def resolve_bindings(components: Sequence[Component], data: JsonObject) -> JsonObject:
    """Serialize parent values first so descendants see the keys sent to the client."""
    bindings = [
        (value.path, component, key)
        for component in components
        for key, value in component
        if isinstance(value, Binding)
    ]
    for path, component, key in sorted(bindings, key=lambda item: item[0].count("/")):
        try:
            value = resolve_pointer(data, path)
        except JsonPointerException as exc:
            raise ValueError("Unresolved data-model binding") from exc
        resolved = type(component).model_validate({**dict(component), key: value})
        if isinstance(getattr(resolved, key), Binding):
            raise ValueError("A binding must resolve to a value")
        # Only structured data has field aliases. A numeric control may read an integer as a float.
        if not isinstance(value, (dict, list)):
            continue
        (normalized,) = resolved.model_dump(
            mode="json", by_alias=True, include={key}, exclude_unset=True
        ).values()
        data = set_pointer(data, path, normalized, inplace=bool(path))
    return data


@runtime_checkable
class ActionGroup(Protocol):
    actions: ActionList | Binding | None


ACTIONS = TypeAdapter(ActionList)


def validate_actions(update: ComponentUpdate, data: JsonObject) -> None:
    """Use the final wire values, including changes made by nested bindings."""
    for component in update.components:
        if isinstance(component, Button):
            actions = [component.action]
        elif isinstance(component, ActionGroup):
            actions = component.actions
            if isinstance(actions, Binding):
                actions = ACTIONS.validate_python(resolve_pointer(data, actions.path))
        else:
            continue
        for action in actions or ():
            if isinstance(action, EventAction):
                UserAction(
                    surface_id=update.surface_id,
                    source_component_id=component.id,
                    **action.event.model_dump(exclude_unset=True),
                )


def snapshot_operations(update: ComponentUpdate, data_model: JsonObject) -> list[JsonObject]:
    """Validate the bindings and the component tree against the final data."""
    surface_id = update.surface_id
    data_model = resolve_bindings(update.components, data_model)
    validate_actions(update, data_model)
    adjacency = {component.id: component.child_ids() for component in update.components}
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
        Create(
            create_surface=Surface(surface_id=surface_id, catalog_id=CatalogId.CAMPUS)
        ).payload(),
        Components(update_components=update).payload(),
        patch_operation(surface_id, "", data_model),
    ]


def compact_surface(
    surface_id: str,
    operations: list[JsonObject],
    *,
    replacement: Sequence[JsonObject | Component] | None = None,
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
