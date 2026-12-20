from enum import StrEnum


class HandleNegotiationRequestAction(StrEnum):
    ACCEPT = "ACCEPT"
    REJECT = "REJECT"
    WITHDRAW = "WITHDRAW"

    def __str__(self) -> str:
        return str(self.value)
