from enum import StrEnum


class ApiResponseListReportStatusCountCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
