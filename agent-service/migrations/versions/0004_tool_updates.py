"""Recover conversation references with completed write results."""

import sqlalchemy as sa
from alembic import op
from sqlalchemy.dialects.postgresql import JSONB

revision = "0004_tool_updates"
down_revision = "0003_pending_inputs"


def upgrade() -> None:
    op.add_column(
        "agent_write_executions",
        sa.Column("tool_updates", JSONB, nullable=False, server_default="{}"),
    )


def downgrade() -> None:
    op.drop_column("agent_write_executions", "tool_updates")
