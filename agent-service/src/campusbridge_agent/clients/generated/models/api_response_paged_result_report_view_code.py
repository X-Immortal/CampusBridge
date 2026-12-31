from enum import StrEnum


class ApiResponsePagedResultReportViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
