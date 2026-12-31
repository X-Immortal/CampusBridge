from enum import StrEnum


class ApiResponsePagedResultPublicReviewViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
