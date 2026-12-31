from enum import StrEnum


class ApiResponseListTaskCandidateViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
