from enum import StrEnum


class ApiResponseReportDecisionViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
