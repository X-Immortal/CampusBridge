from enum import StrEnum


class ApiResponsePostDetailViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
