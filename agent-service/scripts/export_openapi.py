from pathlib import Path

import yaml

from campusbridge_agent.main import app

OUTPUT = Path(__file__).resolve().parents[2] / "docs/agent/openapi.yaml"


if __name__ == "__main__":
    OUTPUT.write_text(
        yaml.safe_dump(app.openapi(), allow_unicode=True, sort_keys=False),  # pyright: ignore[reportUnknownMemberType]
        encoding="utf-8",
    )
