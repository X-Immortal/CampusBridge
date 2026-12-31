from enum import StrEnum


class ApiResponseMyReportCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
