from enum import StrEnum


class ApiResponseModerationDecisionViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
