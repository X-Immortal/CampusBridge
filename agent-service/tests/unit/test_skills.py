import pytest
from support import JWT_SECRET

from campusbridge_agent.config import Settings
from campusbridge_agent.main import create_app
from campusbridge_agent.skills.catalog import knowledge_backend, read_only_files


def test_default_skill_path_is_independent_of_working_directory(monkeypatch, tmp_path):
    monkeypatch.chdir(tmp_path)
    settings = Settings(agent_database_url="postgresql://localhost/test", jwt_secret=JWT_SECRET)
    backend = knowledge_backend(settings.skill_path())
    middleware = read_only_files(backend)
    assert {tool.name for tool in middleware.tools} == {"ls", "glob", "grep", "read_file"}
    assert backend.read("/skills/task-publishing/SKILL.md").file_data
    with pytest.raises(ValueError, match="traversal"):
        backend.read("/skills/../pyproject.toml")


async def test_startup_rejects_missing_or_empty_skill_directory(tmp_path):
    for root, message in ((tmp_path / "missing", "does not exist"), (tmp_path, "Missing skills")):
        settings = Settings(
            agent_database_url="postgresql://localhost/test", jwt_secret=JWT_SECRET, skills_dir=root
        )
        app = create_app(settings)
        with pytest.raises(ValueError, match=message):
            async with app.router.lifespan_context(app):
                pytest.fail("Started without the expected skills")
