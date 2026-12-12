"""Persist canonical source fields, tool catalog, and evaluation cases.

Revision ID: 0001_canonical_pack
Revises:
"""
from alembic import op
import sqlalchemy as sa
from sqlalchemy import inspect
from app.database import Base
from app import models  # register all mapped tables

revision = "0001_canonical_pack"
down_revision = None
branch_labels = None
depends_on = None

def upgrade():
    bind = op.get_bind()
    tables = set(inspect(bind).get_table_names())
    if not tables:
        Base.metadata.create_all(bind)
        return
    additions = {
        "customers": [
            ("country",sa.String(10),sa.text("''")),
            ("tags",sa.JSON(),sa.text("'[]'")),
            ("source_data",sa.JSON(),sa.text("'{}'")),
            ("created_at",sa.DateTime(timezone=True),None),
        ],
        "orders": [
            ("eligible_return_until",sa.DateTime(timezone=True),None),
            ("currency",sa.String(10),sa.text("'INR'")),
            ("payment_status",sa.String(40),sa.text("'unknown'")),
            ("tracking_number",sa.String(120),None),
            ("source_data",sa.JSON(),sa.text("'{}'")),
        ],
        "tickets": [
            ("channel",sa.String(40),sa.text("'email'")),
            ("expected_category",sa.String(50),None),
            ("expected_priority",sa.String(20),None),
            ("expected_sentiment",sa.String(30),None),
            ("expected_escalation",sa.Boolean(),None),
            ("expected_actions",sa.JSON(),sa.text("'[]'")),
            ("source_data",sa.JSON(),sa.text("'{}'")),
        ],
        "knowledge_documents": [
            ("source_path",sa.String(500),sa.text("''")),
            ("version",sa.String(80),sa.text("''")),
        ],
    }
    for table, columns in additions.items():
        if table not in tables:
            continue
        existing = {column["name"] for column in inspect(bind).get_columns(table)}
        for name, type_, default in columns:
            if name not in existing:
                op.add_column(table,sa.Column(name,type_,nullable=True,server_default=default))
    Base.metadata.create_all(bind)

def downgrade():
    # Keep persisted project data intact; remove this revision by restoring a database backup.
    pass
