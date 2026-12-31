from enum import StrEnum


class ApiResponseListMyTaskApplicationViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
