from enum import StrEnum


class ApiResponsePagedResultTaskListItemViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
