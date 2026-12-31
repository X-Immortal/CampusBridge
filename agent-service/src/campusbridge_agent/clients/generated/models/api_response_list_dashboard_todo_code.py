from enum import StrEnum


class ApiResponseListDashboardTodoCode(StrEnum):
    SUCCESS = "SUCCESS"

    def __str__(self) -> str:
        return str(self.value)
