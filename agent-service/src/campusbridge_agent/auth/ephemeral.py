from contextvars import ContextVar
from dataclasses import dataclass


@dataclass(frozen=True)
class AuthorizedDeliveryHint:
    task_id: int
    fulfillment_id: int
    status: str
    route_hint: str


delivery_hints: ContextVar[list[AuthorizedDeliveryHint] | None] = ContextVar(
    "delivery_hints",
    default=None,
)


def publish_delivery_hint(hint: AuthorizedDeliveryHint) -> None:
    """Present an authorized hint during this run without passing it through the model."""
    outbox = delivery_hints.get()
    if outbox is not None:
        outbox.append(hint)
