import logging

from ag_ui.core import EventType, RunErrorEvent, StateDeltaEvent, StateSnapshotEvent
from ag_ui_langgraph import LangGraphAgent

from campusbridge_agent.auth.ephemeral import delivery_hints
from campusbridge_agent.ui.catalog import Delete, SurfaceRef, activity
from campusbridge_agent.ui.surfaces import (
    DRAFT_SURFACE_ID,
    approval_operations,
    delivery_operations,
    draft_operations,
)

# The adapter's exception trace can contain provider request details.
logging.getLogger("ag_ui_langgraph.agent").disabled = True

PUBLIC_STATE = (
    "active_draft",
    "state_version",
    "active_task_context",
    "pending_approval",
    "briefing_done",
)


class CampusUiAgent(LangGraphAgent):
    def __init__(self, graph, context, *, config=None):
        super().__init__(
            name="CampusBridge",
            graph=graph,
            config=config,
            enable_legacy_on_interrupt_event=False,
            emit_interrupt_outcome=True,
            emit_raw_events=False,
            emit_subagent_events=False,
        )
        self.context = context

    def get_stream_kwargs(self, *args, **kwargs):
        options = super().get_stream_kwargs(*args, **kwargs)
        options["context"] = self.context
        return options

    async def events(self, input, snapshot):
        previous = public_state(snapshot.values)
        prior_surfaces = snapshot.values.get("ui_surfaces", {})
        config = {"configurable": {"thread_id": input.thread_id}}

        async for event in self.run(input):
            if hints := delivery_hints.get():
                for hint in hints:
                    surface_id, operations = delivery_operations(hint)
                    yield activity(surface_id, operations)
                hints.clear()
            if event.type == EventType.RUN_STARTED:
                yield event
                yield StateSnapshotEvent(snapshot=previous)
                continue
            if event.type == EventType.RUN_ERROR:
                auth_error = "AUTHENTICATION_REQUIRED" in event.message
                yield RunErrorEvent(
                    code="AUTHENTICATION_REQUIRED" if auth_error else "AGENT_RUN_FAILED",
                    message="请刷新访问令牌" if auth_error else "会话执行失败，请重试",
                    usage=event.usage,
                )
                continue
            if event.type in {
                EventType.STATE_DELTA,
                EventType.STATE_SNAPSHOT,
                EventType.RUN_FINISHED,
            }:
                current = await self.graph.aget_state(config)
                public = public_state(current.values)
                changes = [
                    {"op": "replace", "path": f"/{key}", "value": value}
                    for key, value in public.items()
                    if previous[key] != value
                ]
                if changes:
                    yield StateDeltaEvent(delta=changes)
                if previous["active_draft"] != public["active_draft"]:
                    draft = public["active_draft"]
                    operations = (
                        draft_operations(draft, new=not previous["active_draft"])
                        if draft
                        else [
                            Delete(
                                deleteSurface=SurfaceRef(surfaceId=DRAFT_SURFACE_ID)
                            ).model_dump()
                        ]
                    )
                    yield activity(DRAFT_SURFACE_ID, operations)
                old_approval = previous["pending_approval"]
                next_approval = public["pending_approval"]
                if old_approval and old_approval != next_approval:
                    panel = f"panel_{old_approval['approval_id']}"
                    yield activity(
                        panel, [Delete(deleteSurface=SurfaceRef(surfaceId=panel)).model_dump()]
                    )
                previous = public
                surfaces = current.values.get("ui_surfaces", {})
                for surface_id, operations in surfaces.items():
                    before = prior_surfaces.get(surface_id, [])
                    if before != operations:
                        offset = len(before) if operations[: len(before)] == before else 0
                        yield activity(surface_id, operations[offset:])
                prior_surfaces = surfaces
                if event.type != EventType.RUN_FINISHED:
                    continue
                outcome = event.outcome
                if outcome and outcome.type == "interrupt":
                    current_interrupts = [
                        item for task in current.tasks for item in task.interrupts
                    ]
                    pending = current.values.get("pending_approval")
                    for item, raw in zip(outcome.interrupts, current_interrupts, strict=False):
                        if pending:
                            surface_id, operations = approval_operations(pending, item.id)
                            yield activity(surface_id, operations)
                            is_auth_retry = raw.value.get("type") == "authentication_required"
                            item.reason = (
                                "AUTHENTICATION_REQUIRED" if is_auth_retry else "tool_approval"
                            )
                            item.message = (
                                "请刷新访问令牌后继续审批操作"
                                if is_auth_retry
                                else pending["action_title"]
                            )
                            item.tool_call_id = pending["tool_call_id"]
                            item.metadata = {
                                "approvalId": pending["approval_id"],
                                "stateVersion": pending["state_version"],
                                "allowedDecisions": ["approve", "reject"],
                            }
                            item.response_schema = {
                                "type": "object",
                                "required": ["approvalId", "stateVersion", "decisions"],
                                "properties": {
                                    "approvalId": {"const": pending["approval_id"]},
                                    "stateVersion": {"const": pending["state_version"]},
                                    "decisions": {
                                        "type": "array",
                                        "minItems": 1,
                                        "maxItems": 1,
                                        "items": {
                                            "type": "object",
                                            "properties": {
                                                "type": {"enum": ["approve", "reject"]},
                                            },
                                            "required": ["type"],
                                        },
                                    },
                                },
                            }
                        elif raw.value.get("type") == "ask_user":
                            operations = raw.value["operations"]
                            yield activity(operations[0]["createSurface"]["surfaceId"], operations)
                            item.reason = "ask_user"
                            item.message = raw.value["message"]
                            item.metadata = None
                            item.response_schema = None
                if outcome is None:
                    event.outcome = event.__class__.model_validate(
                        {
                            "threadId": input.thread_id,
                            "runId": input.run_id,
                            "outcome": {"type": "success"},
                        }
                    ).outcome
            yield event


def public_state(values: dict) -> dict:
    state = {key: values.get(key) for key in PUBLIC_STATE}
    state["state_version"] = state["state_version"] or 0
    if pending := state["pending_approval"]:
        state["pending_approval"] = {
            key: pending[key]
            for key in ("approval_id", "action_name", "state_version", "risk_summary")
        }
    return state
