"""Generate the core-service client from the committed OpenAPI contract."""

import shutil
import subprocess
from pathlib import Path
from tempfile import TemporaryDirectory

import yaml
from openapi_python_client import GeneratorData, GeneratorError, Project
from openapi_python_client.config import Config, ConfigFile, MetaType
from openapi_python_client.strings import PythonIdentifier

from campusbridge_agent.tools.catalog import EXPOSED_OPERATIONS, TOOL_NOTES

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


def normalize(document: dict) -> None:
    for tag in document.get("tags", []):
        tag["name"] = TAGS[tag["name"]]
    for path in document["paths"].values():
        for method, operation in path.items():
            if method not in {"get", "post", "put", "patch", "delete", "head", "options", "trace"}:
                continue
            operation["tags"] = [TAGS[tag] for tag in operation.get("tags", [])]
            for definition in [*operation["responses"].values(), operation.get("requestBody", {})]:
                content = definition.get("content", {})
                if "*/*" in content:
                    schema = content.pop("*/*")
                    media_type = (
                        "application/octet-stream"
                        if schema.get("schema", {}).get("format") == "binary"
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


def tool_schema(operation: dict, schemas: dict) -> dict:
    """Expose path, query and JSON fields as one model-facing argument object."""
    parameters = operation.get("parameters", [])
    properties = {p["name"]: p["schema"] for p in parameters}
    required = [p["name"] for p in parameters if p.get("required")]
    if body := operation.get("requestBody"):
        reference = body["content"]["application/json"]["schema"]["$ref"]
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


def generate_operations(project: Project, document: dict) -> None:
    endpoints = {
        (tag, endpoint.name): endpoint
        for tag, group in project.openapi.endpoint_collections_by_tag.items()
        for endpoint in group.endpoints
    }
    spec = {
        op["operationId"]: op
        for path in document["paths"].values()
        for op in path.values()
        if isinstance(op, dict) and "operationId" in op
    }
    operations = {}
    for identifier, name in EXPOSED_OPERATIONS.items():
        operation = spec[identifier]
        key = PythonIdentifier(identifier, prefix=project.config.field_prefix)
        endpoint = endpoints[operation["tags"][0], key]
        schema = tool_schema(operation, document["components"]["schemas"])
        description = [operation["summary"]]
        permission = operation["responses"].get("403", {}).get("description")
        if permission and permission != "无权执行此操作":
            description.append(permission)
        if note := TOOL_NOTES.get(identifier):
            description.append(note)
        operations[name] = (endpoint, schema, "。".join(description))
    template = project.env.get_template("operations.py.jinja")
    text = template.render(operations=operations)
    path = project.package_dir / "operations.py"
    path.write_text(text, encoding="utf-8")
    subprocess.run(["ruff", "check", "--select", "I", "--fix", str(path)], check=True)
    subprocess.run(["ruff", "format", str(path)], check=True)


def main() -> None:
    source = PROJECT.parent / "docs/openapi.yaml"
    document = yaml.safe_load(source.read_text(encoding="utf-8"))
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
        data = GeneratorData.from_dict(document, config=config)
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
