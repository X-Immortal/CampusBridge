from types import SimpleNamespace

from campusbridge_agent.observability.tracing import mask_payload, mask_spans


def test_trace_export_keeps_usage_and_correlation_without_raw_inputs():
    spans = {
        "span": SimpleNamespace(
            attributes={
                "session.id": "th_test",
                "user.id": "pseudonym",
                "langfuse.observation.metadata.trace_id": "trace-test",
                "langfuse.observation.usage_details": '{"input": 52, "cache_read_input_tokens": 34}',
                "langfuse.observation.input": "input with a token",
                "langfuse.observation.output": "private route hint",
                "http.request.header.authorization": "Bearer access-token",
                "langfuse.observation.metadata.email": "private@example.test",
            }
        )
    }
    patch = mask_spans(params=SimpleNamespace(spans=spans)).span_patches["span"]
    assert set(patch.delete_attributes) == {
        "langfuse.observation.input",
        "langfuse.observation.output",
        "http.request.header.authorization",
        "langfuse.observation.metadata.email",
    }
    assert mask_payload(data={"email": "private@example.test"}) == "[redacted]"
