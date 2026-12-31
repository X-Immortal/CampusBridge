from enum import StrEnum


class ApiResponsePagedResultContentItemViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
