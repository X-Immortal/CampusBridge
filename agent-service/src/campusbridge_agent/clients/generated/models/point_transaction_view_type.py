from enum import StrEnum


class PointTransactionViewType(StrEnum):
    DAILY_CHECK_IN = "DAILY_CHECK_IN"
    ESCROW_FREEZE = "ESCROW_FREEZE"
    ESCROW_REFUND = "ESCROW_REFUND"
    ESCROW_SETTLE = "ESCROW_SETTLE"
    INITIAL_VERIFICATION = "INITIAL_VERIFICATION"

    def __str__(self) -> str:
        return str(self.value)
