import os
import subprocess
import sys
import time
from pathlib import Path
from secrets import token_hex

import pytest
from support import JWT_SECRET

from campusbridge_agent.config import Settings

PROJECT = Path(__file__).resolve().parents[2]


@pytest.fixture(scope="session")
def eval_dsn():
    configured = os.getenv("AGENT_DATABASE_URL")
    if configured:
        yield configured
        return
    password = token_hex(24)
    container = subprocess.check_output(
        [
            "docker",
            "run",
            "--rm",
            "-d",
            "--label",
            "campusbridge.test=agent-evals",
            "--tmpfs",
            "/var/lib/postgresql/data:rw,size=256m",
            "-p",
            "127.0.0.1::5432",
            "-e",
            "POSTGRES_DB=campusbridge_agent",
            "-e",
            f"POSTGRES_PASSWORD={password}",
            "pgvector/pgvector:pg16",
        ],
        text=True,
    ).strip()
    try:
        for _ in range(60):
            if (
                subprocess.run(
                    [
                        "docker",
                        "exec",
                        container,
                        "pg_isready",
                        "-h",
                        "127.0.0.1",
                        "-U",
                        "postgres",
                    ],
                    stdout=subprocess.DEVNULL,
                    stderr=subprocess.DEVNULL,
                    check=False,
                ).returncode
                == 0
            ):
                break
            time.sleep(1)
        else:
            pytest.fail("PostgreSQL did not become ready for agent behavior evaluations")
        binding = subprocess.check_output(
            ["docker", "port", container, "5432/tcp"], text=True
        ).strip()
        dsn = f"postgresql://postgres:{password}@127.0.0.1:{binding.rsplit(':', 1)[-1]}/campusbridge_agent"
        subprocess.run(
            [sys.executable, "-m", "alembic", "upgrade", "head"],
            cwd=PROJECT,
            check=True,
            env={**os.environ, "AGENT_DATABASE_URL": dsn, "JWT_SECRET": JWT_SECRET},
        )
        yield dsn
    finally:
        subprocess.run(["docker", "rm", "-f", container], stdout=subprocess.DEVNULL, check=True)


@pytest.fixture
def settings(eval_dsn):
    return Settings(
        agent_database_url=eval_dsn,
        jwt_secret=JWT_SECRET,
        embedding_dims=8,
    )
