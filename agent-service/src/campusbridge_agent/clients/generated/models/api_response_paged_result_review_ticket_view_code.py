from enum import StrEnum


class ApiResponsePagedResultReviewTicketViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
