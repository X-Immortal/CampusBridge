from enum import StrEnum


class NotificationViewRelatedType(StrEnum):
    CONTENT_REVIEW = "CONTENT_REVIEW"
    DISPUTE = "DISPUTE"
    FULFILLMENT = "FULFILLMENT"
    POST = "POST"
    REPORT = "REPORT"
    REVIEW = "REVIEW"
    TASK = "TASK"
    USER = "USER"
    VERIFICATION = "VERIFICATION"

    def __str__(self) -> str:
        return str(self.value)
