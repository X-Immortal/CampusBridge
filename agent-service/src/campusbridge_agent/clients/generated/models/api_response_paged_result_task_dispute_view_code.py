from enum import StrEnum


class ApiResponsePagedResultTaskDisputeViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
