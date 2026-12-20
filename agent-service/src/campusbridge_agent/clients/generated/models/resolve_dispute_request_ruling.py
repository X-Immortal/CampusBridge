from enum import StrEnum


class ResolveDisputeRequestRuling(StrEnum):
    FAVOR_PROVIDER = "FAVOR_PROVIDER"
    NO_FAULT_RELEASE = "NO_FAULT_RELEASE"
    PROVIDER_BREACH = "PROVIDER_BREACH"
    REQUESTER_BREACH_REFUNDED = "REQUESTER_BREACH_REFUNDED"
    REQUESTER_BREACH_SETTLED = "REQUESTER_BREACH_SETTLED"

    def __str__(self) -> str:
        return str(self.value)
