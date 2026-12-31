"""Bridge A2UI renderer state, surface snapshots and AG-UI events."""

from typing import Final, Literal

from a2ui.core.schema.v0_9 import server_to_client as wire
from a2ui.core.schema.v0_9.server_to_client import ServerToClientMessage as Operation
from a2ui.core.validation import ValidationConfig, analyze_topology
from a2ui.utils.renderer_state import RendererState  # pyright: ignore[reportMissingTypeStubs]
from ag_ui_langgraph import A2UI_OPERATIONS_KEY  # pyright: ignore[reportMissingTypeStubs]
from langchain_core.callbacks.manager import adispatch_custom_event
from pydantic import JsonValue, TypeAdapter

from campusbridge_agent.schemas import JsonObject
from campusbridge_agent.ui.catalog import CAMPUS

type Presentation = Literal["inline", "canvas"]
Operations = TypeAdapter(list[Operation])
VERSION: Final = "v0.9.1"


def _wire(message: Operation) -> JsonObject:
    return message.model_dump(mode="json", by_alias=True, exclude_unset=True, exclude_none=True)


def component_update(surface_id: str, components: list[JsonObject]) -> JsonObject:
    return _wire(
        wire.UpdateComponentsMessage(
            version=VERSION,
            updateComponents=wire.UpdateComponents(surfaceId=surface_id, components=components),
        )
    )


def patch_operation(surface_id: str, path: str, value: JsonValue) -> JsonObject:
    return _wire(
        wire.UpdateDataModelMessage(
            version=VERSION,
            updateDataModel=wire.UpdateDataModel(surfaceId=surface_id, path=path, value=value),
        )
    )


def surface_operations(
    surface_id: str,
    components: list[JsonObject],
    data_model: JsonObject,
    *,
    presentation: Presentation = "inline",
) -> list[JsonObject]:
    create = wire.CreateSurfaceMessage(
        version=VERSION,
        createSurface=wire.CreateSurface(
            surfaceId=surface_id, catalogId=CAMPUS.id, sendDataModel=presentation == "canvas"
        ),
    )
    return [
        _wire(create),
        component_update(surface_id, components),
        patch_operation(surface_id, "", data_model),
    ]


def commit_surface(
    surface_id: str, operations: list[JsonObject], *, previous: list[JsonObject] | None = None
) -> list[JsonObject]:
    """Validate the batch and return a replayable A2UI snapshot."""
    state = RendererState([CAMPUS])
    if previous:
        state.commit(previous)
    state.commit(operations)
    if not previous:
        return operations
    surface = state.get_surface(surface_id)
    if surface is None:
        raise ValueError("未找到对应的界面")
    nodes = surface.components_model.get_all()
    # v0.9.1 can detach old children by replacing a parent. A fresh renderer
    # must only receive the tree still reachable from the root.
    if any("updateComponents" in op for op in operations):
        reachable = analyze_topology(nodes, config=ValidationConfig(allow_orphan_components=True))
        nodes = {key: node for key, node in nodes.items() if key in reachable}
    components = [node.component_tree for node in nodes.values()]
    data: JsonValue = surface.data_model.get("")
    if not isinstance(data, dict):
        raise ValueError("界面数据根节点应为对象")
    return [
        previous[0],
        component_update(surface_id, components),
        patch_operation(surface_id, "", data),
    ]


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
