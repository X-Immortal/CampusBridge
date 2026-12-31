"""Read completed components from streaming show_ui arguments, before tool execution."""

from dataclasses import dataclass, field
from typing import TypedDict

from a2ui.inference_formats.direct_json.json_reader import (  # pyright: ignore[reportMissingTypeStubs]
    PartialReadCache,
    read_partial_message_items,
)
from a2ui.utils.renderer_state import RendererState  # pyright: ignore[reportMissingTypeStubs]
from ag_ui.core import ActivitySnapshotEvent
from ag_ui_langgraph import A2UI_OPERATIONS_KEY  # pyright: ignore[reportMissingTypeStubs]
from pydantic import TypeAdapter

from campusbridge_agent.schemas import Identifier, JsonObject
from campusbridge_agent.ui.catalog import CAMPUS
from campusbridge_agent.ui.operations import component_update, surface_operations

SURFACE_ID = TypeAdapter(Identifier)


class PartialInput(TypedDict, total=False):
    surface_id: str
    components: list[JsonObject]
    data_model: JsonObject | None


@dataclass
class InlinePreview:
    buffer: str = ""
    cache: PartialReadCache = field(default_factory=PartialReadCache)
    renderer: RendererState = field(default_factory=lambda: RendererState([CAMPUS]))
    displayed: int = 0

    def feed(self, delta: str, used: set[str]) -> ActivitySnapshotEvent | None:
        self.buffer += delta
        if "}" not in delta:
            return None
        try:
            parts = read_partial_message_items(self.buffer, (), {"components"}, cache=self.cache)
            if len(parts) != 1 or parts[0][1]:
                return None
            args: PartialInput | None = parts[0][0]
            if not isinstance(args, dict):
                return None
            key = SURFACE_ID.validate_python(args.get("surface_id"))
            components = args.get("components")
            data = args.get("data_model", {})
            if (
                key in used
                or not isinstance(components, list)
                or len(components) <= self.displayed
                or not isinstance(data, dict)
            ):
                return None
            operations = surface_operations(key, components, data)
            if self.displayed:
                self.renderer.apply(component_update(key, components[self.displayed :]))
            else:
                self.renderer.apply(operations)
        except (ValueError, RecursionError):
            # The final tool commits the complete batch and checks its topology.
            return None
        self.displayed = len(components)
        return ActivitySnapshotEvent(
            message_id=key,
            activity_type="a2ui-surface",
            content={
                "surfaceId": key,
                "presentation": "inline",
                "building": True,
                A2UI_OPERATIONS_KEY: operations,
            },
        )
