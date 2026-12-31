from enum import StrEnum


class ApiResponsePointAccountViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
