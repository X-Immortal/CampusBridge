"""Generate the core-service client from the committed OpenAPI contract."""

import shutil
import subprocess
from pathlib import Path
from tempfile import TemporaryDirectory
from typing import TYPE_CHECKING, Literal, NotRequired, TypedDict

import yaml
from openapi_python_client import Project
from openapi_python_client.config import Config, ConfigFile, MetaType
from openapi_python_client.parser import GeneratorData
from openapi_python_client.parser.errors import GeneratorError
from openapi_python_client.parser.openapi import Endpoint
from openapi_python_client.parser.properties import AnyProperty, ModelProperty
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


class BodyFields(TypedDict):
    properties: dict[str, JsonObject]
    required: NotRequired[list[str]]


class Document(TypedDict):
    tags: NotRequired[list[dict[str, str]]]
    paths: dict[str, dict[str, OperationSpec]]
    components: dict[Literal["schemas"], dict[str, BodyFields]]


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


def fix_optional_multi_media_body_imports(output: Path) -> None:
    # 0.30.0 can omit Unset from endpoints combining optional JSON and multipart bodies.
    for endpoint in (output / "api").glob("*/*.py"):
        text = endpoint.read_text(encoding="utf-8")
        if "| Unset = UNSET" in text and "from ...types import UNSET, Response\n" in text:
            endpoint.write_text(
                text.replace(
                    "from ...types import UNSET, Response\n",
                    "from ...types import UNSET, Response, Unset\n",
                    1,
                ),
                encoding="utf-8",
            )


def adapt_response_models(output: Path) -> None:
    # Only normalize response data. Explicit nulls in request bodies carry editing intent.
    for model in (output / "models").glob("api_response_*.py"):
        text = model.read_text(encoding="utf-8")
        if text.count("d = dict(src_dict)") != 1:
            raise ValueError(f"Unexpected response model template in {model.name}")
        text = text.replace(
            "from ..types import",
            "from ...responses import response_fields\nfrom ..types import",
            1,
        ).replace("d = dict(src_dict)", "d = response_fields(src_dict)")
        model.write_text(text, encoding="utf-8")


def tool_schema(operation: OperationSpec, schemas: dict[str, BodyFields]) -> "ToolSchema":
    """Expose path, query and JSON fields as one model-facing argument object."""
    parameters = operation.get("parameters") or []
    properties = {p["name"]: p["schema"] for p in parameters}
    required = [p["name"] for p in parameters if p.get("required")]
    if body := operation.get("requestBody"):
        reference = body.get("content", {})["application/json"]["schema"]["$ref"]
        if not isinstance(reference, str):
            raise ValueError(f"{operation['operationId']} 缺少请求体引用")
        fields = schemas[reference.removeprefix("#/components/schemas/")]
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
            for field in (envelope.required_properties or []) + (
                envelope.optional_properties or []
            ):
                if field.python_name != "data" or isinstance(field, AnyProperty):
                    continue
                payload = field.inner_property if isinstance(field, ListProperty) else field
                if isinstance(payload, ModelProperty):
                    models.add(payload.class_info.name)
                results.add(field.get_base_type_string().as_unembedded_code())
    return sorted(models), sorted(results)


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
        schema = tool_schema(operation, document["components"]["schemas"])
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
    text = template.render(operations=operations, models=models, results=results)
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
        project = Project(openapi=data, config=config, custom_template_path=PROJECT / "scripts")
        if errors := project.build():
            raise ValueError(errors)
        project.env.filters["repr"] = repr
        generate_operations(project, document)
        fix_optional_multi_media_body_imports(output)
        adapt_response_models(output)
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
