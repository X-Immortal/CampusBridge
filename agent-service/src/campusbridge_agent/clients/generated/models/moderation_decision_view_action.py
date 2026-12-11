from enum import StrEnum


class ModerationDecisionViewAction(StrEnum):
    DISMISSED = "DISMISSED"
    PUNISHED = "PUNISHED"

    def __str__(self) -> str:
        return str(self.value)
