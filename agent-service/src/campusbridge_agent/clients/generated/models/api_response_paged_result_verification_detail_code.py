from enum import StrEnum


class ApiResponsePagedResultVerificationDetailCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
