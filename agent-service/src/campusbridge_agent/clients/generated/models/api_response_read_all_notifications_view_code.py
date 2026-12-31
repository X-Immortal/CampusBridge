from enum import StrEnum


class ApiResponseReadAllNotificationsViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
