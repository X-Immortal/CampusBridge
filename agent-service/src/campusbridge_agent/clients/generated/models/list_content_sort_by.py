from enum import StrEnum


class ListContentSortBy(StrEnum):
    CREATED_AT = "CREATED_AT"
    DEADLINE = "DEADLINE"

    def __str__(self) -> str:
        return str(self.value)
