from enum import StrEnum


class ApiResponseDashboardTrendCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
