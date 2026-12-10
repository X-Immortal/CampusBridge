from enum import StrEnum


class TaskCandidateViewCreditLevel(StrEnum):
    EXCELLENT = "EXCELLENT"
    FAIR = "FAIR"
    GOOD = "GOOD"
    GREAT = "GREAT"
    POOR = "POOR"

    def __str__(self) -> str:
        return str(self.value)
