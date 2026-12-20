from enum import StrEnum


class PageTaskDraftsSortBy(StrEnum):
    NEWEST = "NEWEST"
    OLDEST = "OLDEST"

    def __str__(self) -> str:
        return str(self.value)
