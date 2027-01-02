from enum import StrEnum

from sqlalchemy import (
    BigInteger,
    Boolean,
    CheckConstraint,
    Column,
    DateTime,
    Enum,
    ForeignKey,
    ForeignKeyConstraint,
    Index,
    MetaData,
    String,
    Table,
    func,
)
from sqlalchemy.dialects.postgresql import JSONB


class ThreadStatus(StrEnum):
    ACTIVE = "ACTIVE"
    ARCHIVED = "ARCHIVED"


metadata = MetaData()
account_settings = Table(
    "agent_account_settings",
    metadata,
    Column("user_id", BigInteger, primary_key=True, autoincrement=False),
    Column("memory_enabled", Boolean, nullable=False, server_default="true"),
    Column("memory_since", DateTime(timezone=True)),
)
threads = Table(
    "agent_threads",
    metadata,
    Column("thread_id", String(64), primary_key=True),
    Column("user_id", BigInteger, nullable=False),
    Column("title", String(120)),
    Column("confirm_important_actions", Boolean, nullable=False, server_default="true"),
    Column("active_surface_id", String(80)),
    ForeignKeyConstraint(
        ["thread_id", "active_surface_id"],
        ["agent_surfaces.thread_id", "agent_surfaces.surface_id"],
        name="fk_thread_active_surface",
        use_alter=True,
    ),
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
    Column("created_at", DateTime(timezone=True), nullable=False, server_default=func.now()),
    Column("updated_at", DateTime(timezone=True), nullable=False, server_default=func.now()),
)
Index(
    "ix_agent_threads_owner_updated", threads.c.user_id, threads.c.updated_at, threads.c.thread_id
)

pending_inputs = Table(
    "agent_pending_inputs",
    metadata,
    Column("id", BigInteger, primary_key=True),
    Column(
        "thread_id", String(64), ForeignKey(threads.c.thread_id, ondelete="CASCADE"), nullable=False
    ),
    Column("message_id", String(64), nullable=False),
    Column("message", JSONB, nullable=False),
)
Index("ix_agent_pending_inputs_thread_id", pending_inputs.c.thread_id, pending_inputs.c.id)

surfaces = Table(
    "agent_surfaces",
    metadata,
    Column(
        "thread_id",
        String(64),
        ForeignKey(threads.c.thread_id, ondelete="CASCADE"),
        primary_key=True,
    ),
    Column("surface_id", String(80), primary_key=True),
    Column("presentation", String(6), nullable=False),
    Column("operations", JSONB, nullable=False),
    Column("title", String(80)),
    Column("summary", String(240)),
    Column("revision", BigInteger),
    CheckConstraint(
        "(presentation = 'inline' AND title IS NULL AND summary IS NULL) OR "
        "(presentation = 'canvas' AND title IS NOT NULL AND btrim(title) <> '' "
        "AND summary IS NOT NULL AND btrim(summary) <> '')",
        name="ck_surface_description",
    ),
    CheckConstraint(
        "(presentation = 'inline' AND revision IS NULL) OR "
        "(presentation = 'canvas' AND revision IS NOT NULL AND revision > 0)",
        name="ck_surface_presentation",
    ),
)
