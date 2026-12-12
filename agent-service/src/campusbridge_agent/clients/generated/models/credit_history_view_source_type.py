from enum import StrEnum


class CreditHistoryViewSourceType(StrEnum):
    DISPUTE = "DISPUTE"
    FULFILLMENT = "FULFILLMENT"
    MODERATION_DECISION = "MODERATION_DECISION"
    REVIEW = "REVIEW"
    VERIFICATION = "VERIFICATION"

    def __str__(self) -> str:
        return str(self.value)
