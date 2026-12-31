from enum import StrEnum


class ApiResponsePagedResultNotificationViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
