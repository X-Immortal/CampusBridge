from enum import StrEnum


class MyFulfillmentViewMyRole(StrEnum):
    PROVIDER = "PROVIDER"
    REQUESTER = "REQUESTER"

    def __str__(self) -> str:
        return str(self.value)
