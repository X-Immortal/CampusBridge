from enum import StrEnum


class ApiResponsePagedResultPostViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
