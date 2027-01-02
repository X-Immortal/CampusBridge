"""Generate the core-service client from the committed OpenAPI contract."""

import shutil
import subprocess
from pathlib import Path
from string import Formatter
from tempfile import TemporaryDirectory
from typing import TYPE_CHECKING, Literal, NotRequired, TypedDict

import yaml
from langchain_core.utils.json_schema import dereference_refs
from openapi_python_client import Project
from openapi_python_client.config import Config, ConfigFile, MetaType
from openapi_python_client.parser import GeneratorData
from openapi_python_client.parser.errors import GeneratorError
from openapi_python_client.parser.openapi import Endpoint
from openapi_python_client.parser.properties import ModelProperty
from openapi_python_client.parser.properties.list_property import ListProperty
from openapi_python_client.strings import PythonIdentifier

from campusbridge_agent.schemas import JsonObject
from campusbridge_agent.tools.catalog import EXPOSED_OPERATIONS, TOOL_NOTES

if TYPE_CHECKING:
    from campusbridge_agent.clients.business_api import ToolSchema

PROJECT = Path(__file__).resolve().parents[1]
TARGET = PROJECT / "src/campusbridge_agent/clients/generated"
TAGS = {
    "任务与履约": "tasks",
    "任务申请": "task_applications",
    "公开评价": "public_reviews",
    "内容发现": "discovery",
    "内容治理": "moderation",
    "后台用户管理": "admin_users",
    "实名审核": "verification_review",
    "履约争议": "disputes",
    "履约评价": "reviews",
    "校园实名认证": "verifications",
    "校园社区": "community",
    "用户举报": "reports",
    "用户关注": "follows",
    "用户资料": "users",
    "登录与注册": "auth",
    "私聊": "chat",
    "站内积分": "points",
    "站内通知": "notifications",
    "账号安全": "account",
    "运营看板": "dashboard",
}


# Only the fields read or normalized before the generator validates the full document.
# Keep the original JSON Schema keywords and numeric bounds for model-facing tools.
class Parameter(TypedDict):
    name: str
    schema: JsonObject
    required: NotRequired[bool]


class Payload(TypedDict, total=False):
    description: str
    content: dict[str, dict[Literal["schema"], JsonObject]]


class OperationSpec(TypedDict):
    operationId: str
    tags: list[str]
    summary: str
    parameters: NotRequired[list[Parameter]]
    requestBody: NotRequired[Payload]
    responses: dict[str, Payload]


class ModelSchema(TypedDict):
    properties: dict[str, JsonObject]
    required: list[str]


class Document(TypedDict):
    components: dict[Literal["schemas"], dict[str, ModelSchema]]
    tags: NotRequired[list[dict[str, str]]]
    paths: dict[str, dict[str, OperationSpec]]


def normalize(document: Document) -> None:
    for tag in document.get("tags", []):
        tag["name"] = TAGS[tag["name"]]
    for path in document["paths"].values():
        for method, operation in path.items():
            if method not in {"get", "post", "put", "patch", "delete", "head", "options", "trace"}:
                continue
            operation["tags"] = [TAGS[tag] for tag in operation.get("tags", [])]
            definitions = list(operation["responses"].values())
            if body := operation.get("requestBody"):
                definitions.append(body)
            for definition in definitions:
                if (content := definition.get("content")) and "*/*" in content:
                    schema = content.pop("*/*")
                    media_type = (
                        "application/octet-stream"
                        if schema["schema"].get("format") == "binary"
                        else "application/json"
                    )
                    content.setdefault(media_type, schema)


def tool_schema(operation: OperationSpec, document: Document) -> "ToolSchema":
    """Expose path, query and JSON fields as one model-facing argument object."""
    parameters = operation.get("parameters") or []
    properties = {p["name"]: p["schema"] for p in parameters}
    required = [p["name"] for p in parameters if p.get("required")]
    if body := operation.get("requestBody"):
        fields = dereference_refs(
            body.get("content", {})["application/json"]["schema"],
            full_schema=dict(document),
            skip_keys=[],
        )
        if properties.keys() & fields["properties"].keys():
            raise ValueError(f"{operation['operationId']} 的请求参数与正文字段重名")
        properties.update(fields["properties"])
        required.extend(fields.get("required", []))
    return {
        "type": "object",
        "properties": properties,
        "required": required,
        "additionalProperties": False,
    }


def result_types(endpoints: list[Endpoint]) -> tuple[list[str], list[str]]:
    """Use the SDK's success payload classes, including list elements and scalar results."""
    models: set[str] = set()
    results: set[str] = set()
    for endpoint in endpoints:
        for response in endpoint.responses.patterns:
            envelope = response.prop
            if not response.status_code.pattern.startswith("2") or not isinstance(
                envelope, ModelProperty
            ):
                continue
            for field in envelope.required_properties or []:
                if field.python_name != "data":
                    continue
                payload = field.inner_property if isinstance(field, ListProperty) else field
                if isinstance(payload, ModelProperty):
                    models.add(payload.class_info.name)
                results.add(field.get_base_type_string().as_unembedded_code())
    return sorted(models), sorted(results)


# Each template is shared by every operation returning the corresponding SDK types.
RESOURCE_URIS = {
    "task/{id}": ("TaskView", "TaskDetailView", "TaskListItemView", "AppliedTaskView"),
    "task/{taskId}": ("TaskOverviewItem", "MessageTask"),
    "draft/{id}": ("TaskDraftView",),
    "post/{id}": ("PostView",),
    "post/{postId}": ("MessagePost",),
    "user/{userId}": (
        "UserProfileView",
        "UserHomepageView",
        "UserFollowView",
        "UserSearchView",
        "MessageUser",
        "TaskReputation",
    ),
    "user/{id}": ("NotificationActor",),
    "notification/{id}": ("NotificationView",),
    "reply/{postId}/{id}": ("ReplyView",),
    "reply/{postId}/{replyId}": ("MessageReply",),
    "application/{taskId}/{id}": ("TaskApplicationView",),
    "application/{taskId}/{applicationId}": ("TaskCandidateView",),
    "proof/{taskId}/{id}": ("CompletionProofView",),
    "negotiation/{taskId}/{id}": ("NegotiationView",),
}

# These responses identify the parent task only in the request path.
TASK_SCOPED = {
    "TaskCandidateView": ("list_task_applications",),
    "NegotiationView": ("get_task_detail", "request_task_release", "handle_task_release"),
}

IMAGE_URIS = {
    "read_user_avatar": "user/{userId}/avatar",
    "read_message_image": "message/{conversationId}/{messageId}/image",
    "read_post_image": "post/{postId}/image/{fileId}",
    "read_completion_image": "proof/{taskId}/{proofId}/image/{fileId}",
    "read_dispute_image": "dispute/{id}/image/{fileId}",
}


# One avatar per result object. Keep the business URL and add the model-facing URI.
AVATAR_FIELDS = {
    "UserProfileView": ("avatarUrl", "userId"),
    "UserHomepageView": ("avatarUrl", "userId"),
    "UserSearchView": ("avatarUrl", "userId"),
    "UserFollowView": ("avatarUrl", "userId"),
    "NotificationActor": ("avatarUrl", "id"),
    "TaskCandidateView": ("avatarUrl", "applicantId"),
    "PostView": ("authorAvatarUrl", "authorId"),
    "ReplyView": ("authorAvatarUrl", "authorId"),
    "PublicReviewView": ("reviewerAvatarUrl", "reviewerId"),
    "ConversationView": ("peerAvatarUrl", "peerUserId"),
}


def validate_uri(owner: str, path: str, fields: dict[str, JsonObject], required: list[str]) -> None:
    for _, key, _, _ in Formatter().parse(path):
        if key and (key not in required or fields.get(key, {}).get("type") != "integer"):
            raise ValueError(f"{owner}.{key} 必须是 URI 可用的必填整数")


def resource_templates(document: Document, tools: dict[str, "ToolSchema"]) -> dict[str, str]:
    templates: dict[str, str] = {}
    for path, names in RESOURCE_URIS.items():
        for name in names:
            model = document["components"]["schemas"][name]
            local_path = path
            if name in TASK_SCOPED:
                for tool in TASK_SCOPED[name]:
                    schema = tools[tool]
                    validate_uri(tool, "{taskId}", schema["properties"], schema["required"])
                local_path = path.replace("{taskId}", "")
            validate_uri(name, local_path, model["properties"], model["required"])
            templates[name] = "cb://" + path
    for name, (url, user_id) in AVATAR_FIELDS.items():
        model = document["components"]["schemas"][name]
        if url not in model["properties"]:
            raise ValueError(f"{name}.{url} 缺少头像地址字段")
        validate_uri(name, "{" + user_id + "}", model["properties"], model["required"])
    for tool, path in IMAGE_URIS.items():
        schema = tools[tool]
        validate_uri(tool, path, schema["properties"], schema["required"])
    return templates


def generate_operations(project: Project, document: Document) -> None:
    endpoints = {
        (str(tag), endpoint.name): endpoint
        for tag, group in project.openapi.endpoint_collections_by_tag.items()
        for endpoint in group.endpoints
    }
    spec = {
        op["operationId"]: op
        for path in document["paths"].values()
        for op in path.values()
        if "operationId" in op
    }
    operations: dict[str, tuple[Endpoint, ToolSchema, str]] = {}
    for identifier, name in EXPOSED_OPERATIONS.items():
        operation = spec[identifier]
        key = PythonIdentifier(identifier, prefix=project.config.field_prefix)
        endpoint = endpoints[operation["tags"][0], key]
        schema = tool_schema(operation, document)
        description = [operation["summary"]]
        forbidden = operation["responses"].get("403")
        permission = forbidden.get("description") if forbidden else None
        if permission and permission != "无权执行此操作":
            description.append(permission)
        if note := TOOL_NOTES.get(identifier):
            description.append(note)
        operations[name] = (endpoint, schema, "。".join(description))
    template = project.env.get_template("operations.py.jinja")
    models, results = result_types([endpoint for endpoint, _, _ in operations.values()])
    templates = resource_templates(document, {name: op[1] for name, op in operations.items()})
    text = template.render(
        operations=operations,
        models=sorted(set(models).union(templates, AVATAR_FIELDS)),
        avatars=AVATAR_FIELDS,
        task_scoped=TASK_SCOPED,
        results=results,
        resources=templates,
        images={name: "cb://" + path for name, path in IMAGE_URIS.items()},
    )
    path = project.package_dir / "operations.py"
    path.write_text(text, encoding="utf-8")
    subprocess.run(["ruff", "check", "--select", "I", "--fix", str(path)], check=True)
    subprocess.run(["ruff", "format", str(path)], check=True)


def main() -> None:
    source = PROJECT.parent / "docs/openapi.yaml"
    document: Document = yaml.safe_load(source.read_text(encoding="utf-8"))
    normalize(document)
    with TemporaryDirectory() as directory:
        output = Path(directory) / "generated"
        config = Config.from_sources(
            config_file=ConfigFile(),
            meta_type=MetaType.NONE,
            document_source=source,
            output_path=output,
            file_encoding="utf-8",
            overwrite=False,
        )
        data = GeneratorData.from_dict(dict(document), config=config)
        if isinstance(data, GeneratorError):
            raise ValueError(data)
        # The 0.30.0 template references Unset in every multi-content request signature.
        for group in data.endpoint_collections_by_tag.values():
            for endpoint in group.endpoints:
                if len(endpoint.bodies) > 1:
                    endpoint.relative_imports.add("from ...types import Unset")
        project = Project(openapi=data, config=config, custom_template_path=PROJECT / "scripts")
        if errors := project.build():
            raise ValueError(errors)
        project.env.filters["repr"] = repr
        generate_operations(project, document)
        for generated_file in output.rglob("*.py"):
            target_file = TARGET / generated_file.relative_to(output)
            target_file.parent.mkdir(parents=True, exist_ok=True)
            if not target_file.exists() or target_file.read_bytes() != generated_file.read_bytes():
                shutil.copyfile(generated_file, target_file)
        for old_file in TARGET.rglob("*.py"):
            if not (output / old_file.relative_to(TARGET)).exists():
                old_file.unlink()


if __name__ == "__main__":
    main()
