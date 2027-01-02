import asyncio
import hashlib
import hmac
import logging
import re
from typing import Any
from uuid import UUID

from langchain_core.callbacks import BaseCallbackHandler
from langchain_core.messages import BaseMessage
from langfuse import Langfuse
from langfuse.langchain import CallbackHandler
from langfuse.types import MaskOtelSpansParams, MaskOtelSpansResult, OtelSpanPatch

from campusbridge_agent.config import Settings

TRACE_ID = re.compile(r"[0-9a-f]{32}")
TRACE_CREDENTIAL = re.compile(
    r"(?i)\b(?:Bearer\s+)?eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+"
)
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
    def __init__(self, key: str | None, trace_id: str, metadata: dict[str, str | None]) -> None:
        super().__init__(public_key=key, trace_context={"trace_id": trace_id})
        self.correlation = metadata

    def on_chain_start(
        self,
        serialized: dict[str, Any] | None,
        inputs: object,
        *,
        metadata: dict[str, Any] | None = None,
        **kwargs: Any,
    ) -> None:
        super().on_chain_start(
            serialized,
            None,
            metadata=self.correlation,
            **kwargs,
        )

    def on_chain_end(self, outputs: dict[str, Any], *, run_id: UUID, **kwargs: Any) -> None:
        kwargs["inputs"] = None
        super().on_chain_end({}, run_id=run_id, **kwargs)

    def on_chat_model_start(
        self,
        serialized: dict[str, Any] | None,
        messages: list[list[BaseMessage]],
        *,
        metadata: dict[str, Any] | None = None,
        **kwargs: Any,
    ) -> None:
        safe_metadata = {
            key: value
            for key, value in (metadata or {}).items()
            if key in {"ls_provider", "ls_model_name", "ls_model_type"}
        }
        super().on_chat_model_start(
            serialized,
            [],
            metadata={**self.correlation, **safe_metadata},
            **kwargs,
        )

    def on_tool_start(
        self,
        serialized: dict[str, Any] | None,
        input_str: str,
        *,
        run_id: UUID,
        metadata: dict[str, Any] | None = None,
        **kwargs: Any,
    ) -> None:
        kwargs["inputs"] = None
        super().on_tool_start(serialized, "", run_id=run_id, metadata=self.correlation, **kwargs)

    def on_tool_end(self, output: object, *, run_id: UUID, **kwargs: Any) -> None:
        kwargs["inputs"] = None
        super().on_tool_end(None, run_id=run_id, **kwargs)

    def on_tool_error(self, error: BaseException, **kwargs: Any) -> None:
        super().on_tool_error(RuntimeError(type(error).__name__), **kwargs)

    def on_chain_error(self, error: BaseException, **kwargs: Any) -> None:
        super().on_chain_error(RuntimeError(type(error).__name__), **kwargs)

    def on_llm_error(self, error: BaseException, **kwargs: Any) -> None:
        super().on_llm_error(RuntimeError(type(error).__name__), **kwargs)


class Tracing:
    def __init__(self, settings: Settings) -> None:
        self.key = settings.langfuse_public_key
        self.secret = settings.jwt_secret.get_secret_value().encode()
        self.client: Langfuse | None = None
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
        self, trace_id: str, thread_id: str | None, user_id: UUID
    ) -> list[BaseCallbackHandler]:
        if self.client is None:
            return []
        trace_id = TRACE_CREDENTIAL.sub("[credential]", trace_id)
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
