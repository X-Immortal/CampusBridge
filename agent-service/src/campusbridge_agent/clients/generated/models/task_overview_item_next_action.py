from enum import StrEnum


class TaskOverviewItemNextAction(StrEnum):
    CONFIRM = "CONFIRM"
    RESPOND = "RESPOND"
    RESUBMIT = "RESUBMIT"
    SELECT_PROVIDER = "SELECT_PROVIDER"
    SUBMIT = "SUBMIT"

    def __str__(self) -> str:
        return str(self.value)
