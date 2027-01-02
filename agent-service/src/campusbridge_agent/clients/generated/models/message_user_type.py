from enum import StrEnum


class MessageUserType(StrEnum):
    USER = "user"

    def __str__(self) -> str:
        return str(self.value)
