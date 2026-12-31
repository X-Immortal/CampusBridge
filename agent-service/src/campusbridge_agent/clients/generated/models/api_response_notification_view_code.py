from enum import StrEnum


class ApiResponseNotificationViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
