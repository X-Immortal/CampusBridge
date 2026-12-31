from enum import StrEnum


class ApiResponseReplyLocationCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
