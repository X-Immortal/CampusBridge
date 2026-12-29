from sqlalchemy import select
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.ext.asyncio import AsyncEngine

from campusbridge_agent.memory.schema import account_settings
from campusbridge_agent.schemas import AssistantSettings


class AccountSettings:
    def __init__(self, engine: AsyncEngine) -> None:
        self.engine = engine

    async def get(self, user_id: int) -> AssistantSettings:
        query = select(account_settings).where(account_settings.c.user_id == user_id)
        async with self.engine.connect() as connection:
            row = (await connection.execute(query)).one_or_none()
        return (
            AssistantSettings.model_validate(row, from_attributes=True)
            if row
            else AssistantSettings()
        )

    async def update(self, user_id: int, patch: AssistantSettings) -> AssistantSettings:
        fields = patch.model_dump(exclude_unset=True)
        if not fields:
            return await self.get(user_id)
        statement = (
            insert(account_settings)
            .values(user_id=user_id, **fields)
            .on_conflict_do_update(index_elements=[account_settings.c.user_id], set_=fields)
            .returning(account_settings)
        )
        async with self.engine.begin() as connection:
            row = (await connection.execute(statement)).one()
        return AssistantSettings.model_validate(row, from_attributes=True)
