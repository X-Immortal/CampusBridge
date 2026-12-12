from enum import StrEnum


class TaskOverviewItemNextAction(StrEnum):
    CONFIRM = "CONFIRM"
    RESUBMIT = "RESUBMIT"
    SELECT_PROVIDER = "SELECT_PROVIDER"
    SUBMIT = "SUBMIT"

    def __str__(self) -> str:
        return str(self.value)
