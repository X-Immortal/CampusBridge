from pathlib import Path

from deepagents.backends import CompositeBackend, FilesystemBackend, StateBackend
from deepagents.middleware.filesystem import FilesystemMiddleware
from deepagents.middleware.skills import SkillsMiddleware

EXPECTED_SKILLS = frozenset(
    {
        "a2ui",
        "task-publishing",
        "task-discovery-and-matching",
        "fulfillment-and-dispute",
        "community-and-campus-guide",
    }
)


def knowledge_backend(root: Path) -> CompositeBackend:
    """Mount the published skills alongside the current thread's private archive."""
    if not root.is_dir():
        raise ValueError(f"Skills directory does not exist: {root}")
    missing = sorted(name for name in EXPECTED_SKILLS if not (root / name / "SKILL.md").is_file())
    if missing:
        raise ValueError(f"Missing skills: {', '.join(missing)}")
    return CompositeBackend(
        default=StateBackend(),
        routes={"/skills/": FilesystemBackend(root_dir=root, virtual_mode=True)},
    )


def skill_index(backend: CompositeBackend) -> SkillsMiddleware:
    return SkillsMiddleware(
        backend=backend,
        sources=["/skills/"],
        system_prompt=(
            "可按需通过 read_file 阅读技能说明及其中引用的文件，引用路径相对于技能目录。"
            "\n{skills_locations}\n{skills_load_warnings}\n{skills_list}"
        ),
    )


def read_only_files(backend: CompositeBackend) -> FilesystemMiddleware:
    return FilesystemMiddleware(
        backend=backend,
        tools=["read_file"],
        system_prompt="",
        tool_token_limit_before_evict=None,
        human_message_token_limit_before_evict=None,
    )
