"""Keep steering messages until they are part of the conversation checkpoint."""

import sqlalchemy as sa
from alembic import op
from sqlalchemy.dialects.postgresql import JSONB

revision = "0003_pending_inputs"
down_revision = "0002_account_settings"


def upgrade() -> None:
    op.add_column(
        "agent_threads", sa.Column("pending_inputs", JSONB, nullable=False, server_default="[]")
    )


def downgrade() -> None:
    op.drop_column("agent_threads", "pending_inputs")
