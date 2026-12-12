from enum import StrEnum


class ContentItemViewStatus(StrEnum):
    OPEN = "OPEN"
    PUBLISHED = "PUBLISHED"

    def __str__(self) -> str:
        return str(self.value)
