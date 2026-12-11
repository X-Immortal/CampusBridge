from enum import StrEnum


class DashboardTodoType(StrEnum):
    CONTENT_REVIEW = "CONTENT_REVIEW"
    DISPUTED_TASK = "DISPUTED_TASK"
    REPORT = "REPORT"
    VERIFICATION = "VERIFICATION"

    def __str__(self) -> str:
        return str(self.value)
