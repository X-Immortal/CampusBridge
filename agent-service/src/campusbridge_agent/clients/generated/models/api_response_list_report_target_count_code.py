from enum import StrEnum


class ApiResponseListReportTargetCountCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
