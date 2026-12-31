from enum import StrEnum


class ApiResponseListTaskStatusCountCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
