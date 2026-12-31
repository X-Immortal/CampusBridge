from enum import StrEnum


class ApiResponsePagedResultMyReportCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
