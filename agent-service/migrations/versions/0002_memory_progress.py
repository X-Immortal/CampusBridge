"""Track the account recall revision and per-thread extraction position."""

import sqlalchemy as sa
from alembic import op

revision = "0002_memory_progress"
down_revision = "0001_agent_schema"


def upgrade() -> None:
    op.add_column(
        "agent_account_settings",
        sa.Column("memory_revision", sa.BigInteger, nullable=False, server_default="0"),
    )
    op.add_column("agent_account_settings", sa.Column("memory_since", sa.DateTime(timezone=True)))
    for name in ("memory_cursor", "memory_end", "memory_turns"):
        op.add_column(
            "agent_threads", sa.Column(name, sa.BigInteger, nullable=False, server_default="0")
        )
    op.add_column("agent_threads", sa.Column("memory_last_at", sa.DateTime(timezone=True)))
    op.create_index(
        "ix_agent_threads_memory_pending",
        "agent_threads",
        ["memory_last_at"],
        postgresql_where=sa.text("memory_last_at IS NOT NULL"),
    )


def downgrade() -> None:
    op.drop_index("ix_agent_threads_memory_pending", table_name="agent_threads")
    for name in ("memory_last_at", "memory_turns", "memory_end", "memory_cursor"):
        op.drop_column("agent_threads", name)
    op.drop_column("agent_account_settings", "memory_since")
    op.drop_column("agent_account_settings", "memory_revision")
