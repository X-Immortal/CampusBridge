from typing import Literal
from uuid import uuid4

from pydantic import BaseModel, JsonValue
from sqlalchemy import delete, func, select, update
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.ext.asyncio import AsyncEngine
from sqlalchemy.sql import ColumnElement

from campusbridge_agent.memory.schema import ExecutionStatus, write_executions
from campusbridge_agent.runtime import AgentRuntimeContext
from campusbridge_agent.schemas import PendingApproval


class Execution(BaseModel):
    status: ExecutionStatus
    param_digest: str
    result_summary: dict[str, JsonValue]


class Executions:
    def __init__(self, engine: AsyncEngine) -> None:
        self.engine = engine

    def _identity(
        self, context: AgentRuntimeContext, approval_id: str
    ) -> tuple[ColumnElement[bool], ...]:
        table = write_executions.c
        return (
            table.user_id == context.user_id,
            table.thread_id == context.thread_id,
            table.approval_id == approval_id,
        )

    async def get(self, context: AgentRuntimeContext, approval_id: str) -> Execution | None:
        columns = write_executions.c
        query = select(columns.status, columns.param_digest, columns.result_summary).where(
            *self._identity(context, approval_id)
        )
        async with self.engine.connect() as connection:
            row = (await connection.execute(query)).mappings().one_or_none()
        return Execution.model_validate(row) if row is not None else None

    async def claim(self, context: AgentRuntimeContext, approval: PendingApproval) -> bool:
        statement = (
            insert(write_executions)
            .values(
                execution_key=uuid4().hex,
                user_id=context.user_id,
                thread_id=context.thread_id,
                approval_id=approval["approval_id"],
                action_name=approval["action_name"],
                param_digest=approval["param_digest"],
                result_summary={},
            )
            .on_conflict_do_nothing(constraint="uq_agent_write_approval")
            .returning(
                write_executions.c.execution_key,
            )
        )
        async with self.engine.begin() as connection:
            return (await connection.execute(statement)).scalar_one_or_none() is not None

    async def finish(
        self,
        context: AgentRuntimeContext,
        approval: PendingApproval,
        status: Literal[ExecutionStatus.SUCCEEDED, ExecutionStatus.FAILED],
        result: dict[str, JsonValue],
    ) -> None:
        statement = (
            update(write_executions)
            .where(
                *self._identity(context, approval["approval_id"]),
                write_executions.c.status == ExecutionStatus.PENDING,
            )
            .values(
                status=status,
                result_summary=result,
                business_entity_id=result.get("id") or result.get("taskId"),
                updated_at=func.now(),
            )
            .returning(write_executions.c.execution_key)
        )
        async with self.engine.begin() as connection:
            (await connection.execute(statement)).scalar_one()

    async def release_pending(self, context: AgentRuntimeContext, approval_id: str) -> None:
        statement = (
            delete(write_executions)
            .where(
                *self._identity(context, approval_id),
                write_executions.c.status == ExecutionStatus.PENDING,
            )
            .returning(write_executions.c.execution_key)
        )
        async with self.engine.begin() as connection:
            (await connection.execute(statement)).scalar_one()
