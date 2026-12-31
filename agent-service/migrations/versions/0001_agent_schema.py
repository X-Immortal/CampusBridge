"""Enable pgvector and create account settings, conversation threads and canvases."""

import sqlalchemy as sa
from alembic import op
from sqlalchemy.dialects.postgresql import JSONB

revision = "0001_agent_schema"
down_revision = None


def upgrade() -> None:
    op.execute("CREATE EXTENSION IF NOT EXISTS vector")
    op.create_table(
        "agent_account_settings",
        sa.Column("user_id", sa.BigInteger, primary_key=True, autoincrement=False),
        sa.Column("confirm_important_actions", sa.Boolean, nullable=False, server_default="true"),
        sa.Column("memory_enabled", sa.Boolean, nullable=False, server_default="true"),
        sa.Column("memory_revision", sa.BigInteger, nullable=False, server_default="0"),
        sa.Column("memory_since", sa.DateTime(timezone=True)),
    )
    op.create_table(
        "agent_threads",
        sa.Column("thread_id", sa.String(64), primary_key=True),
        sa.Column("user_id", sa.BigInteger, nullable=False),
        sa.Column("title", sa.String(120)),
        sa.Column("pending_inputs", JSONB, nullable=False, server_default="[]"),
        sa.Column("status", sa.String(10), nullable=False, server_default="ACTIVE"),
        sa.Column("last_message_preview", sa.String(160)),
        sa.Column("memory_cursor", sa.BigInteger, nullable=False, server_default="0"),
        sa.Column("memory_end", sa.BigInteger, nullable=False, server_default="0"),
        sa.Column("memory_turns", sa.BigInteger, nullable=False, server_default="0"),
        sa.Column("memory_last_at", sa.DateTime(timezone=True)),
        sa.Column(
            "created_at", sa.DateTime(timezone=True), nullable=False, server_default=sa.func.now()
        ),
        sa.Column(
            "updated_at", sa.DateTime(timezone=True), nullable=False, server_default=sa.func.now()
        ),
        sa.CheckConstraint("status IN ('ACTIVE', 'ARCHIVED')", name="ck_agent_thread_status"),
    )
    op.create_index(
        "ix_agent_threads_owner_updated",
        "agent_threads",
        ["user_id", "updated_at", "thread_id"],
    )
    op.create_index(
        "ix_agent_threads_memory_pending",
        "agent_threads",
        ["memory_last_at"],
        postgresql_where=sa.text("memory_last_at IS NOT NULL"),
    )

    op.create_table(
        "agent_canvases",
        sa.Column(
            "thread_id",
            sa.String(64),
            sa.ForeignKey("agent_threads.thread_id", ondelete="CASCADE"),
            primary_key=True,
        ),
        sa.Column("surface_id", sa.String(80), primary_key=True),
        sa.Column("operations", JSONB, nullable=False),
        sa.Column("revision", sa.BigInteger, nullable=False, server_default="1"),
        sa.Column("open", sa.Boolean, nullable=False, server_default="true"),
    )


def downgrade() -> None:
    op.drop_table("agent_canvases")
    op.drop_table("agent_threads")
    op.drop_table("agent_account_settings")
