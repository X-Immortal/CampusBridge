import asyncio
import json
from collections import deque
from collections.abc import AsyncIterator, Mapping, Sequence
from datetime import UTC, datetime, timedelta
from typing import Any, Self
from uuid import uuid4

import httpx
import httpx2
from a2ui.core.resolution.data_context import DataContext
from a2ui.utils.renderer_state import RendererState  # pyright: ignore[reportMissingTypeStubs]
from core_data import draft_view, envelope, error_response, task_item
from fastapi import FastAPI
from langchain_core.callbacks import AsyncCallbackManagerForLLMRun, CallbackManagerForLLMRun
from langchain_core.language_models import BaseChatModel
from langchain_core.messages import AIMessage, AIMessageChunk, BaseMessage, HumanMessage
from langchain_core.outputs import ChatGeneration, ChatGenerationChunk, ChatResult
from langchain_core.tools import BaseTool
from pydantic import PrivateAttr
from starlette.types import ASGIApp
from support import WINDOW_ID, auth_headers, business_id

from campusbridge_agent.api.dependencies import AppServices
from campusbridge_agent.clients.generated.models.error_response_code import ErrorResponseCode
from campusbridge_agent.config import Settings
from campusbridge_agent.harness.state import graph_config
from campusbridge_agent.main import create_app
from campusbridge_agent.models.registry import ModelRegistry
from campusbridge_agent.ui.catalog import CAMPUS

PREFIX = "/api/agent/v1"


# Keep raw HTTP and SSE bodies intact so tests can inspect omitted fields and malformed payloads.
type WireObject = dict[str, Any]
type Events = list[WireObject]


class ScriptedModel(BaseChatModel):
    _replies: deque[AIMessage] = PrivateAttr(default_factory=deque[AIMessage])
    _calls: list[list[BaseMessage]] = PrivateAttr(default_factory=list[list[BaseMessage]])
    _bindings: list[tuple[str, ...]] = PrivateAttr(default_factory=list[tuple[str, ...]])

    @property
    def _llm_type(self) -> str:
        return "scripted"

    @property
    def calls(self) -> list[list[BaseMessage]]:
        return self._calls

    def enqueue(self, *messages: AIMessage) -> None:
        self._replies.extend(messages)

    @property
    def bound_tools(self) -> tuple[str, ...]:
        return self._bindings[-1]

    def bind_tools(self, tools: Sequence[object], **kwargs: Any) -> Self:
        self._bindings.append(tuple(tool.name for tool in tools if isinstance(tool, BaseTool)))
        return self

    def _next(self, messages: list[BaseMessage]) -> AIMessage:
        self._calls.append(messages)
        return self._replies.popleft() if self._replies else AIMessage(content="处理完成")

    def _generate(
        self,
        messages: list[BaseMessage],
        stop: list[str] | None = None,
        run_manager: CallbackManagerForLLMRun | None = None,
        **kwargs: Any,
    ) -> ChatResult:
        return ChatResult(generations=[ChatGeneration(message=self._next(messages))])

    async def _astream(
        self,
        messages: list[BaseMessage],
        stop: list[str] | None = None,
        run_manager: AsyncCallbackManagerForLLMRun | None = None,
        **kwargs: Any,
    ) -> AsyncIterator[ChatGenerationChunk]:
        message = self._next(messages)
        for character in message.text:
            yield ChatGenerationChunk(message=AIMessageChunk(content=character))
        for index, call in enumerate(message.tool_calls):
            yield ChatGenerationChunk(
                message=AIMessageChunk(
                    content="",
                    tool_call_chunks=[
                        {
                            "name": call["name"],
                            "args": json.dumps(call["args"], ensure_ascii=False),
                            "id": call["id"],
                            "index": index,
                        }
                    ],
                )
            )


def paused_model(
    before_call: int = 0, partial: str | list[AIMessageChunk] | None = None
) -> tuple[ScriptedModel, asyncio.Event, asyncio.Event]:
    entered, release = asyncio.Event(), asyncio.Event()

    class Paused(ScriptedModel):
        async def _astream(
            self,
            messages: list[BaseMessage],
            stop: list[str] | None = None,
            run_manager: AsyncCallbackManagerForLLMRun | None = None,
            **kwargs: Any,
        ) -> AsyncIterator[ChatGenerationChunk]:
            if len(self.calls) == before_call and not entered.is_set():
                if isinstance(partial, list):
                    for chunk in partial:
                        yield ChatGenerationChunk(message=chunk)
                elif partial:
                    yield ChatGenerationChunk(message=AIMessageChunk(content=partial))
                entered.set()
                await release.wait()
            async for item in super()._astream(messages, stop, run_manager, **kwargs):
                yield item

    return Paused(), entered, release


def tool_call(name: str, args: Mapping[str, object], call_id: str = "scripted-tool") -> AIMessage:
    return AIMessage(content="", tool_calls=[{"name": name, "args": dict(args), "id": call_id}])


def question_call(
    key: str = "question",
    *,
    questions: Sequence[Mapping[str, object]] | None = None,
) -> AIMessage:
    return tool_call(
        "ask_user",
        {"questions": questions or [{"id": "value", "prompt": "请补充说明"}]},
        key,
    )


def answer(events: Events, payload: object, index: int = 0) -> list[WireObject]:
    item = events[-1]["outcome"]["interrupts"][index]
    return [{"interruptId": item["id"], "status": "resolved", "payload": payload}]


def success(data: object, *, status: int = 200) -> httpx2.Response:
    return httpx2.Response(status, json=envelope(data))


def task_fields() -> WireObject:
    return {
        "category": "ERRAND",
        "matchingMode": "DIRECT_ACCEPT",
        "title": "代取快递",
        "description": "把纸箱送到图书馆",
        "campus": "仙林",
        "location": "菜鸟驿站",
        "deliveryDeadline": (datetime.now(UTC) + timedelta(days=2))
        .replace(microsecond=0)
        .isoformat(),
        "deadline": (datetime.now(UTC) + timedelta(days=1)).replace(microsecond=0).isoformat(),
        "rewardType": "ONLINE",
        "rewardAmount": 10,
        "requiresProof": False,
        "completionStandard": "送到后发消息",
    }


class BusinessStub:
    def __init__(self) -> None:
        self.calls: list[tuple[str, str, WireObject, str]] = []
        self.queries: list[httpx2.QueryParams] = []
        self.drafts: dict[str, WireObject] = {}
        self.publish_requests: list[WireObject] = []
        self.expire_publishes = 0
        self.balance = 50
        self.routes: dict[
            tuple[str, str],
            WireObject | list[WireObject] | int | None | Exception | httpx2.Response,
        ] = {}
        self.task: WireObject = task_item(myRole="REQUESTER")

    def save(self, draft_id: str, fields: WireObject) -> WireObject:
        fields = {
            **draft_view(draft_id),
            **fields,
            "draftVersion": self.drafts.get(draft_id, {}).get("draftVersion", 0) + 1,
            "updatedAt": datetime.now(UTC).isoformat(),
        }
        self.drafts[draft_id] = fields
        return fields

    async def respond(self, request: httpx2.Request) -> httpx2.Response:
        method = request.method
        path = request.url.path.removeprefix("/api/v1")
        kwargs: WireObject = json.loads(request.content) if request.content else {}
        self.queries.append(request.url.params)
        self.calls.append((method, path, kwargs, request.headers["Authorization"]))
        if (method, path) in self.routes:
            result = self.routes[(method, path)]
            if isinstance(result, Exception):
                raise result
            return result if isinstance(result, httpx2.Response) else success(result)
        if path == "/notifications":
            return success({"items": [], "page": 1, "size": 20, "total": 0})
        if path == "/task-drafts" and method == "POST":
            return success(self.save(business_id(100 + len(self.drafts)), kwargs), status=201)
        if path == "/task-drafts/page":
            return success(
                {
                    "items": list(self.drafts.values()),
                    "total": len(self.drafts),
                    "page": 1,
                    "size": 20,
                }
            )
        if path.startswith("/task-drafts/"):
            draft_id = path.split("/")[2]
            if draft_id not in self.drafts:
                return error_response(404, ErrorResponseCode.TASK_NOT_FOUND, "任务不存在")
            if (
                method != "GET"
                and int(request.url.params["draftVersion"]) != self.drafts[draft_id]["draftVersion"]
            ):
                return error_response(409, ErrorResponseCode.RESOURCE_CONFLICT, "草稿已被修改")
            if path.endswith("/publish"):
                self.publish_requests.append(kwargs)
                if self.expire_publishes:
                    self.expire_publishes -= 1
                    return error_response(
                        401, ErrorResponseCode.AUTHENTICATION_REQUIRED, "请重新登录"
                    )
                self.drafts.pop(draft_id)
                return success({**self.task, **kwargs})
            if method == "DELETE":
                self.drafts.pop(draft_id)
                return httpx2.Response(204)
            if method == "PUT":
                return success(self.save(draft_id, kwargs))
            return success(self.drafts[draft_id])
        if path == "/points":
            return success(
                {
                    "userId": business_id(101),
                    "balance": self.balance,
                    "recentCheckInDates": ["2026-12-12"],
                    "frozenBalance": 0,
                    "checkedInToday": True,
                }
            )
        if method == "POST" and path == "/tasks":
            self.publish_requests.append(kwargs)
            return success({**self.task, **kwargs}, status=201)
        if path == f"/tasks/{business_id(69)}" and method == "PUT":
            if kwargs["termsVersion"] != self.task["termsVersion"]:
                return error_response(409, ErrorResponseCode.TASK_STATE_CONFLICT, "约定已修改")
            self.task = {
                **self.task,
                **kwargs,
                "termsVersion": kwargs["termsVersion"] + 1,
                "status": "OPEN",
            }
            return success(self.task)
        if path == f"/tasks/{business_id(69)}":
            return success(self.task)
        if path == f"/tasks/{business_id(69)}/cancel":
            self.task["status"] = "CANCELLED"
            return httpx2.Response(204)
        raise AssertionError(f"Unexpected mock Business API call: {method} {path}")


def app_with_model(settings: Settings, model: BaseChatModel, stub: BusinessStub) -> FastAPI:
    return create_app(
        settings,
        models=ModelRegistry(main_agent=model),
        business_transport=httpx2.MockTransport(stub.respond),
    )


def http_client(app: ASGIApp) -> httpx.AsyncClient:
    return httpx.AsyncClient(transport=httpx.ASGITransport(app=app), base_url="http://agent")


async def fill_history(services: AppServices, thread: str) -> list[BaseMessage]:
    config = graph_config(thread)
    # Keep history and the tool schemas between the 85% trigger and 95% prompt reuse limit.
    early: list[BaseMessage] = [
        message
        for i in range(35)
        for message in (
            HumanMessage(content=f"history-{i} [草稿](cb://draft/42?version=3) " + "a" * 3400),
            AIMessage(content=f"reply-{i}"),
        )
    ]
    early[0].response_metadata.update(
        createdAt="2026-04-27T10:00:00+08:00",
    )
    await services.graph.aupdate_state(config, {"messages": early}, as_node="__start__")
    return early


async def create_thread(
    client: httpx.AsyncClient, headers: Mapping[str, str] | None = None, **body: object
) -> str:
    response = await client.post(f"{PREFIX}/threads", json=body, headers=headers or auth_headers())
    assert response.status_code == 200, response.text
    return response.json()["data"]["threadId"]


async def thread_detail(client: httpx.AsyncClient, thread: str) -> WireObject:
    response = await client.get(f"{PREFIX}/threads/{thread}", headers=auth_headers())
    assert response.status_code == 200
    return response.json()["data"]


async def run(
    client: httpx.AsyncClient,
    thread_id: str,
    message: str | Sequence[Mapping[str, object]] | None = None,
    *,
    resume: Sequence[Mapping[str, object]] | None = None,
    headers: Mapping[str, str] | None = None,
    **body: object,
) -> tuple[httpx.Response, Events]:
    payload: WireObject = {
        "threadId": thread_id,
        "runId": f"run_{uuid4().hex}",
        "messages": [{"id": "user-test", "role": "user", "content": message}] if message else [],
        **body,
    }
    if resume is not None:
        payload["resume"] = resume
    response = await client.post(
        f"{PREFIX}/threads/{thread_id}/runs/stream",
        json=payload,
        headers={"X-Window-Id": WINDOW_ID, **(headers or auth_headers())},
    )
    if response.status_code != 200:
        return response, []
    events: Events = [
        json.loads(line.removeprefix("data: "))
        for line in response.text.splitlines()
        if line.startswith("data: ")
    ]
    assert all(
        e["type"] not in {"STATE_SNAPSHOT", "STATE_DELTA", "MESSAGES_SNAPSHOT"} for e in events
    )
    return response, events


def tool_results(events: Events) -> list[Any]:
    return [json.loads(e["content"]) for e in events if e["type"] == "TOOL_CALL_RESULT"]


def finished(events: Events) -> bool:
    last = events[-1]
    return last["type"] == "RUN_FINISHED" and (
        "outcome" not in last or last["outcome"]["type"] == "success"
    )


def button_action(events: Events) -> WireObject:
    snapshot = next(e for e in events if e["type"] == "ACTIVITY_SNAPSHOT")
    content = snapshot["content"]
    renderer = RendererState([CAMPUS])
    renderer.commit(content["a2ui_operations"])
    surface = renderer.get_surface(content["surfaceId"])
    assert surface is not None
    button = next(c for c in surface.components_model.values if c.type == "Button")
    action = DataContext(surface).resolve_action(button.properties["action"])
    return {
        **action["event"],
        "surfaceId": content["surfaceId"],
        "sourceComponentId": button.id,
    }


def approval(events: Events, decision: str = "approve") -> list[WireObject]:
    assert events[-1]["outcome"]["interrupts"][0]["reason"] == "tool_approval", events
    return answer(events, {"type": decision})
