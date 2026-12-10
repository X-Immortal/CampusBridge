from enum import StrEnum


class ReportDecisionViewAction(StrEnum):
    DISMISSED = "DISMISSED"
    PUNISHED = "PUNISHED"

    def __str__(self) -> str:
        return str(self.value)
