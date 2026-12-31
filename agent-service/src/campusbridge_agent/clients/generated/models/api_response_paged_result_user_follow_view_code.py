from enum import StrEnum


class ApiResponsePagedResultUserFollowViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
