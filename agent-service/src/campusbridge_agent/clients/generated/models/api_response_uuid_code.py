from enum import StrEnum


class ApiResponseUUIDCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
