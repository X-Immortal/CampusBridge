from enum import StrEnum

from sqlalchemy import (
    BigInteger,
    CheckConstraint,
    Column,
    DateTime,
    ForeignKey,
    Index,
    MetaData,
    String,
    Table,
    UniqueConstraint,
    func,
)
from sqlalchemy.dialects.postgresql import JSONB


class ThreadStatus(StrEnum):
    ACTIVE = "ACTIVE"
    ARCHIVED = "ARCHIVED"


class ExecutionStatus(StrEnum):
    PENDING = "PENDING"
    SUCCEEDED = "SUCCEEDED"
    FAILED = "FAILED"


metadata = MetaData()
threads = Table(
    "agent_threads",
    metadata,
    Column("thread_id", String(64), primary_key=True),
    Column("user_id", BigInteger, nullable=False),
    Column("title", String(120)),
    Column("active_draft_id", BigInteger),
    Column("status", String(10), nullable=False, server_default=ThreadStatus.ACTIVE),
    Column("last_message_preview", String(160)),
    Column("created_at", DateTime(timezone=True), nullable=False, server_default=func.now()),
    Column("updated_at", DateTime(timezone=True), nullable=False, server_default=func.now()),
    CheckConstraint("status IN ('ACTIVE', 'ARCHIVED')", name="ck_agent_thread_status"),
)
Index(
    "ix_agent_threads_owner_updated", threads.c.user_id, threads.c.updated_at, threads.c.thread_id
)

write_executions = Table(
    "agent_write_executions",
    metadata,
    Column("execution_key", String(64), primary_key=True),
    Column("user_id", BigInteger, nullable=False),
    Column("thread_id", ForeignKey("agent_threads.thread_id"), nullable=False),
    Column("approval_id", String(128), nullable=False),
    Column("action_name", String(100), nullable=False),
    Column("param_digest", String(64), nullable=False),
    Column("status", String(10), nullable=False, server_default=ExecutionStatus.PENDING),
    Column("business_entity_id", BigInteger),
    Column("result_summary", JSONB),
    Column("created_at", DateTime(timezone=True), nullable=False, server_default=func.now()),
    Column("updated_at", DateTime(timezone=True), nullable=False, server_default=func.now()),
    UniqueConstraint("user_id", "thread_id", "approval_id", name="uq_agent_write_approval"),
    CheckConstraint("status IN ('PENDING', 'SUCCEEDED', 'FAILED')", name="ck_agent_write_status"),
)
