"""Store per-account tool authorization and memory controls."""

import sqlalchemy as sa
from alembic import op

revision = "0002_account_settings"
down_revision = "0001_agent_tables"


def upgrade() -> None:
    op.create_table(
        "agent_account_settings",
        sa.Column("user_id", sa.BigInteger, primary_key=True, autoincrement=False),
        sa.Column("confirm_important_actions", sa.Boolean, nullable=False, server_default="true"),
        sa.Column("memory_enabled", sa.Boolean, nullable=False, server_default="true"),
    )


def downgrade() -> None:
    op.drop_table("agent_account_settings")
