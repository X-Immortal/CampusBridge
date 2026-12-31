from enum import StrEnum


class ApiResponsePagedResultTaskDraftViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
