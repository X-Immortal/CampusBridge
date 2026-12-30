from pathlib import Path

from deepagents.backends import CompositeBackend, FilesystemBackend, StateBackend
from deepagents.middleware.filesystem import FilesystemMiddleware
from deepagents.middleware.skills import SkillsMiddleware

FILE_TOOLS = ("ls", "glob", "grep", "read_file")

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
            "通过 ls、glob、grep 和 read_file 查阅 /skills/ 下的技能及参考资料，"
            "或回查 /conversation_history/ 下本会话已归档的原文和图片。"
            "\n{skills_locations}\n{skills_load_warnings}\n{skills_list}"
        ),
    )


def read_only_files(backend: CompositeBackend) -> FilesystemMiddleware:
    return FilesystemMiddleware(
        backend=backend,
        tools=list(FILE_TOOLS),
        system_prompt="",
        tool_token_limit_before_evict=None,
        human_message_token_limit_before_evict=None,
    )
