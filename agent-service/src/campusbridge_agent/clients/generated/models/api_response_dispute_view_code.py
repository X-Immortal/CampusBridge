from enum import StrEnum


class ApiResponseDisputeViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
