from enum import StrEnum


class ApiResponseVoidCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
