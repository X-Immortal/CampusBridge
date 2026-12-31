from enum import StrEnum


class ApiResponseUserProfileViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
