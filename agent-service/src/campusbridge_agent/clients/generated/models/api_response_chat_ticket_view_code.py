from enum import StrEnum


class ApiResponseChatTicketViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
