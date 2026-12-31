from enum import StrEnum


class ApiResponseCompletionProofViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
