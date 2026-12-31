from enum import StrEnum


class ApiResponseReadAllConversationsViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
