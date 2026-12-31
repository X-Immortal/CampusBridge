from enum import StrEnum


class ApiResponsePagedResultFrozenTaskViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
