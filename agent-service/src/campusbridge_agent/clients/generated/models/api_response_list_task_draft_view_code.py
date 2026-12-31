from enum import StrEnum


class ApiResponseListTaskDraftViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
