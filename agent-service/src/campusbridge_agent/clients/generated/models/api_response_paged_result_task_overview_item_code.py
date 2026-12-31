from enum import StrEnum


class ApiResponsePagedResultTaskOverviewItemCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
