"""Project one model response into visible messages without changing model history."""

from collections.abc import Iterator
from dataclasses import dataclass, field
from typing import Self

from ag_ui.core import TextMessageContentEvent, TextMessageEndEvent, TextMessageStartEvent
from langchain_core.messages import AIMessage

from campusbridge_agent.messages import AssistantPhase, MessageContent, MessageMetadata, text_blocks


@dataclass
class ReplyPart:
    message_id: str
    phase: AssistantPhase | None
    tokens: list[str] = field(default_factory=list[str])

    @property
    def text(self) -> str:
        return "".join(self.tokens)


@dataclass
class ReplyText:
    message_id: str
    parts: list[ReplyPart] = field(default_factory=list[ReplyPart])

    @classmethod
    def from_message(cls, message: AIMessage) -> Self:
        reply = cls(str(message.id))
        for phase, text in text_blocks(message.content):
            if text:
                reply.start(phase)
                reply.parts[-1].tokens.append(text)
        return reply

    def start(self, phase: AssistantPhase | None) -> str:
        # A provider may omit the phase on the answer after explicit commentary.
        if not self.parts or phase or self.parts[-1].phase:
            key = self.message_id if not self.parts else f"{self.message_id}:{len(self.parts)}"
            self.parts.append(ReplyPart(key, phase))
        return self.last_id

    @property
    def last_id(self) -> str:
        return self.parts[-1].message_id if self.parts else self.message_id

    def stream(
        self, phase: AssistantPhase | None, event: TextMessageContentEvent
    ) -> Iterator[TextMessageStartEvent | TextMessageContentEvent | TextMessageEndEvent]:
        if phase:
            yield TextMessageEndEvent(message_id=self.last_id)
            yield TextMessageStartEvent(message_id=self.start(phase), role="assistant")
        self.parts[-1].tokens.append(event.delta)
        event.message_id = self.last_id
        yield event

    def partial(self) -> AIMessage | None:
        if not self.parts:
            return None
        # Continue replays a single AIMessage under the original checkpoint ID.
        content: MessageContent
        if len(self.parts) == 1 and not self.parts[0].phase:
            content = self.parts[0].text
        else:
            content = []
            for part in self.parts:
                block = {"type": "text", "text": part.text}
                if part.phase:
                    block["phase"] = part.phase
                content.append(block)
        return AIMessage(
            id=self.message_id,
            content=content,
            response_metadata=MessageMetadata().timestamped(),
        )
