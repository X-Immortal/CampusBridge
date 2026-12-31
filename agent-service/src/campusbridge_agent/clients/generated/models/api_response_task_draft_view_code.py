from enum import StrEnum


class ApiResponseTaskDraftViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
