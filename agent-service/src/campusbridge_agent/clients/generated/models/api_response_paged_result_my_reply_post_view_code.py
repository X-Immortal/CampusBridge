from enum import StrEnum


class ApiResponsePagedResultMyReplyPostViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
