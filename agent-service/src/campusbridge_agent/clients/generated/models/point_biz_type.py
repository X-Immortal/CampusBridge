from enum import StrEnum


class PointBizType(StrEnum):
    CHECK_IN = "CHECK_IN"
    TASK = "TASK"
    VERIFICATION = "VERIFICATION"

    def __str__(self) -> str:
        return str(self.value)
