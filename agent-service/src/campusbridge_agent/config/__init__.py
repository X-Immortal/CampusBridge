from enum import StrEnum
from pathlib import Path

from pydantic import AnyHttpUrl, BaseModel, Field, PostgresDsn, Secret, SecretStr, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class ModelProvider(StrEnum):
    OPENAI = "openai"
    ANTHROPIC = "anthropic"


class ChatModelSettings(BaseModel):
    provider: ModelProvider = ModelProvider.OPENAI
    name: str
    base_url: AnyHttpUrl | None = None
    api_key: SecretStr
    max_input_tokens: int | None = Field(default=None, gt=0)
    use_responses_api: bool | None = None


class EmbeddingSettings(BaseModel):
    name: str
    base_url: AnyHttpUrl | None = None
    api_key: SecretStr


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_nested_delimiter="__",
        extra="ignore",
        env_ignore_empty=True,
        hide_input_in_errors=True,
    )

    agent_database_url: Secret[PostgresDsn]
    business_api_base_url: AnyHttpUrl = AnyHttpUrl("http://127.0.0.1:8080")
    business_health_check: bool = False
    skills_dir: Path | None = None
    jwt_secret: SecretStr
    main_agent: ChatModelSettings | None = None
    main_agent_fallback: ChatModelSettings | None = None
    memory_extraction: ChatModelSettings | None = None
    embedding: EmbeddingSettings | None = None
    embedding_dims: int = Field(default=1536, gt=0)
    memory_extraction_turns: int = Field(default=5, gt=0)
    memory_idle_seconds: int = Field(default=1800, gt=0)
    langfuse_public_key: str | None = None
    langfuse_secret_key: SecretStr | None = None
    langfuse_base_url: AnyHttpUrl | None = None

    def skill_path(self) -> Path:
        package = Path(__file__).resolve().parents[1]
        if package.parent.name == "src":
            root = package.parents[1]
            return root / (self.skills_dir or "skills")
        return package / (self.skills_dir or "skills/data")

    @field_validator("jwt_secret")
    @classmethod
    def validate_jwt_secret(cls, value: SecretStr) -> SecretStr:
        if len(value.get_secret_value().encode()) < 32:
            raise ValueError("JWT_SECRET must contain at least 32 bytes")
        return value
