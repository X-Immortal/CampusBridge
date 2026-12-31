from enum import StrEnum


class ApiResponseAuthorReviewViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
