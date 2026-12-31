from enum import StrEnum


class ApiResponseDashboardSummaryCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
