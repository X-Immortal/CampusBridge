from enum import StrEnum


class TaskOverviewSection(StrEnum):
    PENDING = "PENDING"
    RECENT = "RECENT"

    def __str__(self) -> str:
        return str(self.value)
