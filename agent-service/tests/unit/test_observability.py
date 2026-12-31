from unittest.mock import Mock
from uuid import uuid4

from langchain_core.messages import HumanMessage
from langfuse.langchain import CallbackHandler
from langfuse.types import MaskOtelSpansParams, OtelSpanData, OtelSpanIdentifier

from campusbridge_agent.observability.tracing import ScopedCallback, mask_payload, mask_spans


def test_trace_export_keeps_usage_and_correlation_without_raw_inputs():
    key = OtelSpanIdentifier(trace_id="test", span_id="span")
    spans = {
        key: OtelSpanData(
            trace_id=key.trace_id,
            span_id=key.span_id,
            parent_span_id=None,
            name="tool",
            instrumentation_scope_name=None,
            instrumentation_scope_version=None,
            resource_attributes={},
            attributes={
                "session.id": "th_test",
                "user.id": "pseudonym",
                "langfuse.observation.metadata.trace_id": "trace-test",
                "langfuse.observation.usage_details": '{"input": 52, "cache_read_input_tokens": 34}',
                "langfuse.observation.input": "input with a token",
                "langfuse.observation.output": "private route hint",
                "http.request.header.authorization": "Bearer access-token",
                "langfuse.observation.metadata.email": "private@example.test",
            },
        )
    }
    patch = mask_spans(params=MaskOtelSpansParams(spans=spans)).span_patches[key]
    assert patch is not None
    assert set(patch.delete_attributes) == {
        "langfuse.observation.input",
        "langfuse.observation.output",
        "http.request.header.authorization",
        "langfuse.observation.metadata.email",
    }
    assert mask_payload(data={"email": "private@example.test"}) == "[redacted]"


def test_scoped_callbacks_exclude_raw_tool_arguments_messages_and_failures(monkeypatch):
    monkeypatch.setattr(CallbackHandler, "__init__", lambda self, **kwargs: None)
    correlation: dict[str, str | None] = {"trace_id": "trace-test", "thread_id": "th_test"}
    callback = ScopedCallback(None, "0" * 32, correlation)
    recorder = Mock()
    for name in (
        "on_chain_start",
        "on_chain_end",
        "on_chain_error",
        "on_tool_error",
        "on_chat_model_start",
        "on_tool_start",
        "on_tool_end",
        "on_llm_error",
    ):
        monkeypatch.setattr(CallbackHandler, name, getattr(recorder, name))

    run_id = uuid4()
    callback.on_chain_start(None, {"private": 123}, metadata={"token": "private"})
    callback.on_chain_end({"private": 123}, run_id=run_id, inputs={"private": 123})
    callback.on_chain_error(ValueError("private"))
    callback.on_tool_error(ValueError("private"))
    callback.on_chat_model_start(
        None, [[HumanMessage("private")]], metadata={"ls_model_name": "test", "token": "private"}
    )
    callback.on_tool_start(
        {}, "private", run_id=run_id, inputs={"text": "private"}, metadata={"token": "private"}
    )
    callback.on_tool_end({"private": 123}, run_id=run_id)
    callback.on_llm_error(RuntimeError("private"))
    assert "private" not in str(recorder.mock_calls)
    assert recorder.on_chat_model_start.call_args.kwargs["metadata"] == {
        **correlation,
        "ls_model_name": "test",
    }
    assert recorder.on_tool_start.call_args.kwargs["metadata"] == correlation
    assert recorder.on_tool_start.call_args.kwargs["inputs"] is None
    assert str(recorder.on_llm_error.call_args.args[0]) == "RuntimeError"
