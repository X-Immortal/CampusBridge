from enum import StrEnum


class ApiResponseHomeRecommendationsViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
