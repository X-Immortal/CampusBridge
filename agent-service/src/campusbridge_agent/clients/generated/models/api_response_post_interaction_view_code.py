from enum import StrEnum


class ApiResponsePostInteractionViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
