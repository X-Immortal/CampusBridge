from enum import StrEnum


class ListMyTasksSortBy(StrEnum):
    CREATED_AT_DESC = "CREATED_AT_DESC"
    DEADLINE_ASC = "DEADLINE_ASC"
    DEADLINE_DESC = "DEADLINE_DESC"
    NEWEST = "NEWEST"
    OLDEST = "OLDEST"

    def __str__(self) -> str:
        return str(self.value)
