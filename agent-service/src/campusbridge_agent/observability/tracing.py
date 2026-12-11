import asyncio
import hashlib
import hmac
import logging
import re

from langchain_core.callbacks import BaseCallbackHandler
from langfuse import Langfuse
from langfuse.langchain import CallbackHandler
from langfuse.types import MaskOtelSpansParams, MaskOtelSpansResult, OtelSpanPatch

from campusbridge_agent.auth.privacy import strip_credentials
from campusbridge_agent.config import Settings

TRACE_ID = re.compile(r"[0-9a-f]{32}")
KEEP_ATTRIBUTES = {
    "user.id",
    "session.id",
    "langfuse.trace.name",
    "langfuse.observation.type",
    "langfuse.observation.level",
    "langfuse.observation.completion_start_time",
    "langfuse.observation.model.name",
    "langfuse.observation.usage_details",
    "langfuse.observation.cost_details",
    "langfuse.environment",
    "langfuse.release",
    "langfuse.observation.metadata.trace_id",
    "langfuse.observation.metadata.thread_id",
    "langfuse.observation.metadata.business_error_code",
}


def mask_spans(*, params: MaskOtelSpansParams) -> MaskOtelSpansResult:
    return MaskOtelSpansResult(
        span_patches={
            identifier: OtelSpanPatch(
                delete_attributes=tuple(
                    key for key in span.attributes.keys() if key not in KEEP_ATTRIBUTES
                )
            )
            for identifier, span in params.spans.items()
        }
    )


def mask_payload(*, data: object, **kwargs: object) -> str | None:
    return None if data is None else "[redacted]"


class ScopedCallback(CallbackHandler):
    def __init__(self, key, trace_id, metadata):
        super().__init__(public_key=key, trace_context={"trace_id": trace_id})
        self.correlation = metadata

    def on_chain_start(self, serialized, inputs, *, metadata=None, **kwargs):
        return super().on_chain_start(
            serialized,
            None,
            metadata=self.correlation,
            **kwargs,
        )

    def on_chain_end(self, outputs, **kwargs):
        return super().on_chain_end({}, **{**kwargs, "inputs": None})

    def on_chat_model_start(self, serialized, messages, *, metadata=None, **kwargs):
        safe_metadata = {
            key: value
            for key, value in (metadata or {}).items()
            if key in {"ls_provider", "ls_model_name", "ls_model_type"}
        }
        return super().on_chat_model_start(
            serialized,
            [],
            metadata={**self.correlation, **safe_metadata},
            **kwargs,
        )

    def on_tool_start(self, serialized, input_str, *, metadata=None, **kwargs):
        return super().on_tool_start(
            serialized,
            "",
            metadata=self.correlation,
            **{**kwargs, "inputs": None},
        )

    def on_tool_end(self, output, **kwargs):
        return super().on_tool_end(None, **{**kwargs, "inputs": None})

    def on_tool_error(self, error, **kwargs):
        return super().on_tool_error(RuntimeError(type(error).__name__), **kwargs)

    def on_chain_error(self, error, **kwargs):
        return super().on_chain_error(RuntimeError(type(error).__name__), **kwargs)

    def on_llm_error(self, error, **kwargs):
        return super().on_llm_error(RuntimeError(type(error).__name__), **kwargs)


class Tracing:
    def __init__(self, settings: Settings):
        self.key = settings.langfuse_public_key
        self.secret = settings.jwt_secret.get_secret_value().encode()
        self.client = None
        if self.key and settings.langfuse_secret_key:
            logging.getLogger("langfuse").setLevel(logging.WARNING)
            self.client = Langfuse(
                public_key=self.key,
                secret_key=settings.langfuse_secret_key.get_secret_value(),
                base_url=str(settings.langfuse_base_url) if settings.langfuse_base_url else None,
                mask=mask_payload,
                mask_otel_spans=mask_spans,
            )

    def callbacks(
        self, trace_id: str, thread_id: str | None, user_id: int
    ) -> list[BaseCallbackHandler]:
        if self.client is None:
            return []
        trace_id = strip_credentials(trace_id)
        effective_id = (
            trace_id if TRACE_ID.fullmatch(trace_id) else self.client.create_trace_id(seed=trace_id)
        )
        pseudonym = hmac.new(
            self.secret, f"langfuse:{user_id}".encode(), hashlib.sha256
        ).hexdigest()[:24]
        return [
            ScopedCallback(
                self.key,
                effective_id,
                {
                    "trace_id": trace_id,
                    "thread_id": thread_id,
                    "langfuse_user_id": pseudonym,
                    "langfuse_session_id": thread_id,
                },
            )
        ]

    async def close(self) -> None:
        if self.client is not None:
            await asyncio.to_thread(self.client.shutdown)
