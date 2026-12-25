from pathlib import Path

import yaml
from langchain_core.tools import BaseTool, tool

EXPECTED_SKILLS = frozenset(
    {
        "task-publishing",
        "task-discovery-and-matching",
        "fulfillment-and-dispute",
        "community-and-campus-guide",
    }
)


class SkillCatalog:
    def __init__(self, root: Path) -> None:
        root = root.resolve()
        if not root.is_dir():
            raise ValueError(f"Skills directory does not exist: {root}")
        self.skills: dict[str, str] = {}
        self.references: dict[str, dict[str, str]] = {}
        self.descriptions: dict[str, str] = {}
        for location in sorted(root.glob("*/SKILL.md")):
            if not location.resolve().is_relative_to(root):
                continue
            header, frontmatter, body = location.read_text(encoding="utf-8").split("---", 2)
            meta = yaml.safe_load(frontmatter)
            if (
                header.strip()
                or not isinstance(meta, dict)
                or meta.get("name") != location.parent.name
                or not isinstance(meta.get("description"), str)
                or not body.strip()
            ):
                raise ValueError(f"Invalid skill frontmatter: {location.parent.name}")
            name = meta["name"]
            self.descriptions[name] = meta["description"]
            self.skills[name] = body.strip()
            directory = location.parent / "references"
            self.references[name] = {
                reference.name: reference.read_text(encoding="utf-8")
                for reference in sorted(directory.glob("*.md"))
                if reference.resolve().is_relative_to(location.parent.resolve())
            }

        if missing := EXPECTED_SKILLS - self.skills.keys():
            raise ValueError(f"Missing skills in {root}: {', '.join(sorted(missing))}")

    def index(self) -> str:
        return "\n".join(
            f"- {name}: {description}" for name, description in self.descriptions.items()
        )

    def tool(self) -> BaseTool:
        @tool
        def load_skill(skill_name: str, reference_file: str | None = None) -> str:
            """读取领域技能或已登记的 Markdown 参考文件。"""
            if skill_name not in self.skills:
                return "找不到该技能。"
            if reference_file is None:
                return self.skills[skill_name]
            return self.references[skill_name].get(reference_file, "找不到该参考文件。")

        return load_skill
