from enum import StrEnum


class ApiResponseListReviewViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
