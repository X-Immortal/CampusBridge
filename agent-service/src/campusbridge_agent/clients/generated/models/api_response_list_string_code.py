from enum import StrEnum


class ApiResponseListStringCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
