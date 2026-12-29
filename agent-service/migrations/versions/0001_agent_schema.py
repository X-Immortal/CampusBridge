"""Create account settings, conversation threads and write execution records."""

import sqlalchemy as sa
from alembic import op
from sqlalchemy.dialects.postgresql import JSONB

revision = "0001_agent_schema"
down_revision = None


def upgrade() -> None:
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
        sa.Column("active_draft_id", sa.BigInteger),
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
    op.create_table(
        "agent_write_executions",
        sa.Column("execution_key", sa.String(64), primary_key=True),
        sa.Column("user_id", sa.BigInteger, nullable=False),
        sa.Column(
            "thread_id", sa.String(64), sa.ForeignKey("agent_threads.thread_id"), nullable=False
        ),
        sa.Column("approval_id", sa.String(128), nullable=False),
        sa.Column("action_name", sa.String(100), nullable=False),
        sa.Column("param_digest", sa.String(64), nullable=False),
        sa.Column("status", sa.String(10), nullable=False, server_default="PENDING"),
        sa.Column("business_entity_id", sa.BigInteger),
        sa.Column("result_summary", JSONB),
        sa.Column("tool_updates", JSONB, nullable=False, server_default="{}"),
        sa.Column(
            "created_at", sa.DateTime(timezone=True), nullable=False, server_default=sa.func.now()
        ),
        sa.Column(
            "updated_at", sa.DateTime(timezone=True), nullable=False, server_default=sa.func.now()
        ),
        sa.UniqueConstraint("user_id", "thread_id", "approval_id", name="uq_agent_write_approval"),
        sa.CheckConstraint(
            "status IN ('PENDING', 'SUCCEEDED', 'FAILED')", name="ck_agent_write_status"
        ),
    )


def downgrade() -> None:
    op.drop_table("agent_write_executions")
    op.drop_table("agent_threads")
    op.drop_table("agent_account_settings")
