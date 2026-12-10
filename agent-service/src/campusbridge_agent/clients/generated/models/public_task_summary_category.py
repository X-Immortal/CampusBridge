from enum import StrEnum


class PublicTaskSummaryCategory(StrEnum):
    AGENCY = "AGENCY"
    ERRAND = "ERRAND"
    TUTORING = "TUTORING"

    def __str__(self) -> str:
        return str(self.value)
