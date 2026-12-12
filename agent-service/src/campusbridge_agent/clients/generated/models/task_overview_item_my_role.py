from enum import StrEnum


class TaskOverviewItemMyRole(StrEnum):
    APPLICANT = "APPLICANT"
    PROVIDER = "PROVIDER"
    REQUESTER = "REQUESTER"

    def __str__(self) -> str:
        return str(self.value)
