from enum import StrEnum


class ApiResponsePagedResultReportGroupCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
