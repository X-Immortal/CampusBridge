from enum import StrEnum


class PointTransactionViewBizType(StrEnum):
    CHECK_IN = "CHECK_IN"
    TASK = "TASK"
    VERIFICATION = "VERIFICATION"

    def __str__(self) -> str:
        return str(self.value)
