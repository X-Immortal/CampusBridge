from enum import StrEnum


class ApiResponseBlockStatusViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
