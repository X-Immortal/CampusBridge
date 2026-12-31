from enum import StrEnum


class ApiResponsePagedResultConversationViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
