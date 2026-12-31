from enum import StrEnum


class ApiResponsePinnedReplyViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
