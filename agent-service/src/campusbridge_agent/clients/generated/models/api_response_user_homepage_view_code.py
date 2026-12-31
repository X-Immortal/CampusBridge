from enum import StrEnum


class ApiResponseUserHomepageViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
