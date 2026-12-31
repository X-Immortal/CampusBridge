from enum import StrEnum


class ApiResponsePagedResultUserSearchViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
