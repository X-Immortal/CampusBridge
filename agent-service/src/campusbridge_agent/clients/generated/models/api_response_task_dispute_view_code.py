from enum import StrEnum


class ApiResponseTaskDisputeViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
