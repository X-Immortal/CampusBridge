"""Enable pgvector and create account settings and conversation threads."""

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
    )
    op.create_table(
        "agent_threads",
        sa.Column("thread_id", sa.String(64), primary_key=True),
        sa.Column("user_id", sa.BigInteger, nullable=False),
        sa.Column("title", sa.String(120)),
        sa.Column("pending_inputs", JSONB, nullable=False, server_default="[]"),
        sa.Column("status", sa.String(10), nullable=False, server_default="ACTIVE"),
        sa.Column("last_message_preview", sa.String(160)),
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


def downgrade() -> None:
    op.drop_table("agent_threads")
    op.drop_table("agent_account_settings")
