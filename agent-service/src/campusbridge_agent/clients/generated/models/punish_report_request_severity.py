from enum import StrEnum


class PunishReportRequestSeverity(StrEnum):
    MODERATE = "MODERATE"
    SEVERE = "SEVERE"

    def __str__(self) -> str:
        return str(self.value)
