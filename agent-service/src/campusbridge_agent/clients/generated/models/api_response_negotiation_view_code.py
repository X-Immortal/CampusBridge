from enum import StrEnum


class ApiResponseNegotiationViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
