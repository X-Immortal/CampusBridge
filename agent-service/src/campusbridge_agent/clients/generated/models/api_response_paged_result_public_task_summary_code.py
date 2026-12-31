from enum import StrEnum


class ApiResponsePagedResultPublicTaskSummaryCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
