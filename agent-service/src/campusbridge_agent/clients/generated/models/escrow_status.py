from enum import StrEnum


class EscrowStatus(StrEnum):
    FROZEN = "FROZEN"
    REFUNDED = "REFUNDED"
    SETTLED = "SETTLED"

    def __str__(self) -> str:
        return str(self.value)
