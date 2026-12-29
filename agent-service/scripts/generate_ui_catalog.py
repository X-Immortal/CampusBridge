"""Export the campus A2UI catalog from the Pydantic component models."""

import json
from pathlib import Path

from campusbridge_agent.ui import catalog

if __name__ == "__main__":
    path = Path(catalog.__file__).with_name("campus_catalog.json")
    path.write_text(
        json.dumps(catalog.client_catalog(), ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
