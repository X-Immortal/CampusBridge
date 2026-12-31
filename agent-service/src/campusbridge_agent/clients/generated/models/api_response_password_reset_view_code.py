from enum import StrEnum


class ApiResponsePasswordResetViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
