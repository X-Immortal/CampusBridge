from enum import StrEnum


class ApiResponseMessagePageCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
