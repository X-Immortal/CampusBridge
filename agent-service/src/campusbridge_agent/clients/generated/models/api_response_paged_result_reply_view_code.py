from enum import StrEnum


class ApiResponsePagedResultReplyViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
