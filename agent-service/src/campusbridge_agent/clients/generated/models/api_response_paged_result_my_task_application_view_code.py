from enum import StrEnum


class ApiResponsePagedResultMyTaskApplicationViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
