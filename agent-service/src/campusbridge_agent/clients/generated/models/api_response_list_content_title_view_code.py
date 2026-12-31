from enum import StrEnum


class ApiResponseListContentTitleViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
