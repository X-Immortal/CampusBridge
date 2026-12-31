from enum import StrEnum


class ApiResponsePagedResultPointTransactionViewCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
