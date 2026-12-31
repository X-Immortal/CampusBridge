from enum import StrEnum


class ApiResponseAvatarViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
