"""Enable pgvector and create account settings, threads, pending inputs and surfaces."""

import sqlalchemy as sa
from alembic import op
from sqlalchemy.dialects.postgresql import JSONB

revision = "0001_agent_schema"
down_revision = None


def upgrade() -> None:
    op.execute("CREATE EXTENSION IF NOT EXISTS vector")
    op.create_table(
        "agent_account_settings",
        sa.Column("user_id", sa.Uuid, primary_key=True, autoincrement=False),
        sa.Column("memory_enabled", sa.Boolean, nullable=False, server_default="true"),
        sa.Column("memory_since", sa.DateTime(timezone=True)),
    )
    op.create_table(
        "agent_threads",
        sa.Column("thread_id", sa.Uuid(as_uuid=False), primary_key=True),
        sa.Column("user_id", sa.Uuid, nullable=False),
        sa.Column("title", sa.String(120)),
        sa.Column("confirm_important_actions", sa.Boolean, nullable=False, server_default="true"),
        sa.Column("input_sequence", sa.BigInteger, nullable=False, server_default="0"),
        sa.Column("active_surface_id", sa.Uuid(as_uuid=False)),
        sa.Column("status", sa.String(10), nullable=False, server_default="ACTIVE"),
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
        "agent_pending_inputs",
        sa.Column(
            "thread_id",
            sa.Uuid(as_uuid=False),
            sa.ForeignKey("agent_threads.thread_id", ondelete="CASCADE"),
            primary_key=True,
        ),
        sa.Column("sequence", sa.BigInteger, primary_key=True, autoincrement=False),
        sa.Column("message_id", sa.String(64), nullable=False),
        sa.Column("message", JSONB, nullable=False),
    )
    op.create_table(
        "agent_surfaces",
        sa.Column(
            "thread_id",
            sa.Uuid(as_uuid=False),
            sa.ForeignKey("agent_threads.thread_id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column("surface_id", sa.Uuid(as_uuid=False), primary_key=True),
        sa.UniqueConstraint("thread_id", "surface_id", name="uq_agent_thread_surface"),
        sa.Column("presentation", sa.String(6), nullable=False),
        sa.Column("operations", JSONB, nullable=False),
        sa.Column("title", sa.String(80)),
        sa.Column("summary", sa.String(240)),
        sa.Column("revision", sa.BigInteger),
        sa.CheckConstraint(
            "(presentation = 'inline' AND title IS NULL AND summary IS NULL) OR "
            "(presentation = 'canvas' AND title IS NOT NULL AND btrim(title) <> '' "
            "AND summary IS NOT NULL AND btrim(summary) <> '')",
            name="ck_surface_description",
        ),
        sa.CheckConstraint(
            "(presentation = 'inline' AND revision IS NULL) OR "
            "(presentation = 'canvas' AND revision IS NOT NULL AND revision > 0)",
            name="ck_surface_presentation",
        ),
    )

    op.create_foreign_key(
        "fk_thread_active_surface",
        "agent_threads",
        "agent_surfaces",
        ["thread_id", "active_surface_id"],
        ["thread_id", "surface_id"],
    )


def downgrade() -> None:
    op.drop_constraint("fk_thread_active_surface", "agent_threads", type_="foreignkey")
    op.drop_table("agent_surfaces")
    op.drop_table("agent_pending_inputs")
    op.drop_table("agent_threads")
    op.drop_table("agent_account_settings")
