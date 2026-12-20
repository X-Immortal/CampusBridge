from enum import StrEnum


class UpdateUserProfileRequestCampus(StrEnum):
    仙林 = "仙林"
    浦口 = "浦口"
    苏州 = "苏州"
    鼓楼 = "鼓楼"

    def __str__(self) -> str:
        return str(self.value)
