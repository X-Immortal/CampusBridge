from enum import StrEnum


class ApiResponseListUserBlockViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
