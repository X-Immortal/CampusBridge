from dataclasses import dataclass
from typing import TypedDict

from langchain.chat_models import init_chat_model
from langchain_core.embeddings import Embeddings
from langchain_core.language_models import BaseChatModel
from langchain_openai import OpenAIEmbeddings

from campusbridge_agent.config import ChatModelSettings, ModelProvider, Settings


class ChatOptions(TypedDict, total=False):
    use_responses_api: bool


def chat_model(
    config: ChatModelSettings | None, timeout: int, temperature: float
) -> BaseChatModel | None:
    if config is None:
        return None
    options: ChatOptions = {}
    if config.provider == ModelProvider.OPENAI and config.use_responses_api is not None:
        options["use_responses_api"] = config.use_responses_api
    return init_chat_model(
        config.name,
        model_provider=config.provider,
        api_key=config.api_key.get_secret_value(),
        timeout=timeout,
        temperature=temperature,
        max_retries=0,
        profile={"max_input_tokens": config.max_input_tokens} if config.max_input_tokens else None,
        base_url=str(config.base_url) if config.base_url else None,
        **options,
    )


@dataclass(frozen=True)
class ModelRegistry:
    main_agent: BaseChatModel | None = None
    memory_extraction: BaseChatModel | None = None
    embedding: Embeddings | None = None
    main_agent_fallback: BaseChatModel | None = None

    @classmethod
    def from_settings(cls, settings: Settings) -> "ModelRegistry":
        embedding = None
        if settings.embedding:
            config = settings.embedding
            embedding = OpenAIEmbeddings(
                model=config.name,
                api_key=config.api_key,
                base_url=str(config.base_url) if config.base_url else None,
                dimensions=settings.embedding_dims,
                timeout=15,
                max_retries=1,
            )
        main = chat_model(settings.main_agent, 60, 0.3)
        return cls(
            main_agent=main,
            memory_extraction=chat_model(settings.memory_extraction, 20, 0) or main,
            embedding=embedding,
            main_agent_fallback=chat_model(settings.main_agent_fallback, 60, 0.3),
        )
