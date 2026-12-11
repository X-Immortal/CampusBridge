from enum import StrEnum


class ReportDecisionViewSeverity(StrEnum):
    MINOR = "MINOR"
    MODERATE = "MODERATE"
    SEVERE = "SEVERE"

    def __str__(self) -> str:
        return str(self.value)
