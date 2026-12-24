"""Generate the core-service client from the committed OpenAPI contract."""

import shutil
import subprocess
from pathlib import Path
from tempfile import TemporaryDirectory

import yaml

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


def main() -> None:
    document = yaml.safe_load((PROJECT.parent / "docs/openapi.yaml").read_text(encoding="utf-8"))
    normalize(document)
    with TemporaryDirectory() as directory:
        temp = Path(directory)
        spec = temp / "openapi.yaml"
        spec.write_text(yaml.safe_dump(document, allow_unicode=True), encoding="utf-8")
        output = temp / "generated"
        subprocess.run(
            [
                "openapi-python-client",
                "generate",
                "--path",
                str(spec),
                "--meta",
                "none",
                "--fail-on-warning",
                "--output-path",
                str(output),
            ],
            check=True,
        )
        fix_optional_multi_media_body_imports(output)
        adapt_response_models(output)
        for generated_file in output.rglob("*"):
            if generated_file.is_file():
                target_file = TARGET / generated_file.relative_to(output)
                target_file.parent.mkdir(parents=True, exist_ok=True)
                if (
                    not target_file.exists()
                    or target_file.read_bytes() != generated_file.read_bytes()
                ):
                    shutil.copyfile(generated_file, target_file)
        for old_file in TARGET.rglob("*.py"):
            if not (output / old_file.relative_to(TARGET)).exists():
                old_file.unlink()


if __name__ == "__main__":
    main()
