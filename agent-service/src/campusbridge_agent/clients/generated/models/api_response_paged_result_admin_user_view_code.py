from enum import StrEnum


class ApiResponsePagedResultAdminUserViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
