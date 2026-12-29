"""Build A2UI v0.9.1 messages and validate campus-specific bound values."""

from collections.abc import Sequence
from copy import deepcopy
from typing import Literal

from a2ui.core.basic_catalog.v0_9 import ButtonComponent
from a2ui.core.processing.message_processor import MessageProcessor, MessageProcessorOptions
from a2ui.core.schema.common_types import DataBinding
from a2ui.core.schema.v0_9.server_to_client import (
    CreateSurfaceMessage,
    UpdateComponentsMessage,
    UpdateDataModelMessage,
)
from a2ui.core.schema.v0_9.server_to_client import ServerToClientMessage as Operation
from a2ui.core.state.data_model import DataModel
from a2ui.core.validation.payload_validator import ValidationConfig
from ag_ui_langgraph import A2UI_OPERATIONS_KEY
from langchain_core.callbacks.manager import adispatch_custom_event
from pydantic import JsonValue, TypeAdapter

from campusbridge_agent.schemas import JsonObject
from campusbridge_agent.ui.catalog import CAMPUS
from campusbridge_agent.ui.components import (
    Action,
    ActionList,
    Binding,
    Component,
    ComponentList,
    EventAction,
    UserAction,
)

type Presentation = Literal["inline", "canvas"]
Operations = TypeAdapter(list[Operation])
COMPONENTS = TypeAdapter(ComponentList[Component])
ACTIONS = TypeAdapter(ActionList)
ACTION = TypeAdapter(Action)
VERSION = "v0.9.1"


def _wire(message: Operation) -> JsonObject:
    return message.model_dump(mode="json", by_alias=True, exclude_unset=True)


def component_update(surface_id: str, components: Sequence[JsonObject | Component]) -> JsonObject:
    models = COMPONENTS.validate_python(components)
    if len({component.id for component in models}) != len(models):
        raise ValueError("Duplicate component id")
    payload = [
        model.model_dump(mode="json", by_alias=True, exclude_none=True, exclude_unset=True)
        for model in models
    ]
    return _wire(
        UpdateComponentsMessage.model_validate(
            {
                "version": VERSION,
                "updateComponents": {"surfaceId": surface_id, "components": payload},
            }
        )
    )


def patch_operation(surface_id: str, path: str, value: JsonValue) -> JsonObject:
    return _wire(
        UpdateDataModelMessage.model_validate(
            {
                "version": VERSION,
                "updateDataModel": {"surfaceId": surface_id, "path": path, "value": value},
            }
        )
    )


def surface_operations(
    surface_id: str,
    components: Sequence[JsonObject | Component],
    data_model: JsonObject,
    *,
    presentation: Presentation = "inline",
    building: bool = False,
) -> list[JsonObject]:
    create = _wire(
        CreateSurfaceMessage.model_validate(
            {
                "version": VERSION,
                "createSurface": {
                    "surfaceId": surface_id,
                    "catalogId": CAMPUS.id,
                    "sendDataModel": presentation == "canvas",
                },
            }
        )
    )
    return compact_surface(
        surface_id,
        [
            create,
            component_update(surface_id, components),
            patch_operation(surface_id, "", data_model),
        ],
        building=building,
    )


def _check_bindings(components: Sequence[Component], data: DataModel) -> None:
    # Business projections use camelCase on the wire. Normalize structured parents
    # before checking bindings to their children, keeping scalar types unchanged.
    bindings = [
        (value.path, component, key)
        for component in components
        for key, value in component
        if isinstance(value, (Binding, DataBinding))
    ]
    for path, component, key in sorted(bindings, key=lambda item: item[0].count("/")):
        if (path and not path.startswith("/")) or not data.has_path(path):
            raise ValueError("Unresolved data binding")
        value = data.get(path)
        resolved = type(component).model_validate(
            {**component.model_dump(exclude_unset=True), key: value}, by_name=True
        )
        if isinstance(getattr(resolved, key), (Binding, DataBinding)):
            raise ValueError("A binding must resolve to a value")
        if isinstance(value, (dict, list)):
            (normalized,) = resolved.model_dump(
                mode="json", by_alias=True, include={key}, exclude_unset=True
            ).values()
            data.set(path, normalized)


def _check_actions(surface_id: str, components: Sequence[Component], data: DataModel) -> None:
    for component in components:
        if isinstance(component, ButtonComponent):
            actions = [
                ACTION.validate_python(
                    component.action.model_dump(mode="json", by_alias=True, exclude_unset=True)
                )
            ]
        else:
            actions = getattr(component, "actions", None)
            if isinstance(actions, Binding):
                actions = ACTIONS.validate_python(data.get(actions.path))
        for action in actions or ():
            if isinstance(action, EventAction):
                UserAction(
                    surface_id=surface_id,
                    source_component_id=component.id,
                    **action.event.model_dump(exclude_unset=True),
                )


def compact_surface(
    surface_id: str, operations: list[JsonObject], *, building: bool = False
) -> list[JsonObject]:
    """Materialize a replayable snapshot using the SDK's catalog and state processor."""
    messages = Operations.validate_python(deepcopy(operations))
    if not messages or not isinstance(messages[0], CreateSurfaceMessage):
        raise ValueError("Missing createSurface")
    processor = MessageProcessor(
        [CAMPUS],
        options=MessageProcessorOptions(
            validation_config=ValidationConfig(
                allow_dangling_references=building, allow_orphan_components=building
            )
        ),
    )
    try:
        processor.process_messages(messages)
        surface = processor.model.get_surface(surface_id)
        if surface is None:
            raise ValueError("Unknown A2UI surface")
        nodes = [node.component_tree for node in surface.components_model.values]
        models = COMPONENTS.validate_python(nodes)
        data = surface.data_model
        _check_bindings(models, data)
        _check_actions(surface_id, models, data)
        value = data.get("")
        if not isinstance(value, dict):
            raise ValueError("Surface data model must be an object")
        return [
            _wire(messages[0]),
            component_update(surface_id, models),
            patch_operation(surface_id, "", value),
        ]
    finally:
        processor.dispose()


async def emit_surface(
    surface_id: str,
    operations: list[JsonObject],
    *,
    presentation: Presentation,
    **metadata: JsonValue,
) -> None:
    await adispatch_custom_event(
        "a2ui-surface",
        {
            "presentation": presentation,
            "surfaceId": surface_id,
            A2UI_OPERATIONS_KEY: operations,
            **metadata,
        },
    )
