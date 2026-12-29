from enum import StrEnum

from sqlalchemy import (
    BigInteger,
    Boolean,
    Column,
    DateTime,
    Enum,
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
account_settings = Table(
    "agent_account_settings",
    metadata,
    Column("user_id", BigInteger, primary_key=True, autoincrement=False),
    Column("confirm_important_actions", Boolean, nullable=False, server_default="true"),
    Column("memory_enabled", Boolean, nullable=False, server_default="true"),
)
threads = Table(
    "agent_threads",
    metadata,
    Column("thread_id", String(64), primary_key=True),
    Column("user_id", BigInteger, nullable=False),
    Column("title", String(120)),
    Column("active_draft_id", BigInteger),
    Column("pending_inputs", JSONB, nullable=False, server_default="[]"),
    Column(
        "status",
        Enum(
            ThreadStatus,
            native_enum=False,
            length=10,
            name="ck_agent_thread_status",
            create_constraint=True,
            validate_strings=True,
        ),
        nullable=False,
        server_default=ThreadStatus.ACTIVE,
    ),
    Column("last_message_preview", String(160)),
    Column("created_at", DateTime(timezone=True), nullable=False, server_default=func.now()),
    Column("updated_at", DateTime(timezone=True), nullable=False, server_default=func.now()),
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
    Column(
        "status",
        Enum(
            ExecutionStatus,
            native_enum=False,
            length=10,
            name="ck_agent_write_status",
            create_constraint=True,
            validate_strings=True,
        ),
        nullable=False,
        server_default=ExecutionStatus.PENDING,
    ),
    Column("business_entity_id", BigInteger),
    Column("result_summary", JSONB),
    Column("tool_updates", JSONB, nullable=False, server_default="{}"),
    Column("created_at", DateTime(timezone=True), nullable=False, server_default=func.now()),
    Column("updated_at", DateTime(timezone=True), nullable=False, server_default=func.now()),
    UniqueConstraint("user_id", "thread_id", "approval_id", name="uq_agent_write_approval"),
)
