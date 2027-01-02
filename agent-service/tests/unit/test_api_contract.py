import re

from campusbridge_agent.main import create_app


def test_openapi_describes_agent_responses_and_stream():
    schema = create_app().openapi()
    definitions = schema["components"]["schemas"]
    assert set(definitions["ResponseMeta"]["required"]) == {"requestId", "timestamp"}
    operations = [
        op["operationId"] for methods in schema["paths"].values() for op in methods.values()
    ]
    assert len(operations) == len(set(operations))
    assert all(re.fullmatch("[a-z][a-zA-Z0-9]*", name) for name in operations)
    for path, methods in schema["paths"].items():
        for operation in methods.values():
            responses = operation["responses"]
            assert not {"422", "4XX", "5XX"} & responses.keys()
            assert {"500", "default"} <= responses.keys()
            if path.endswith("/health"):
                assert "401" not in responses and "503" in responses
            else:
                assert {"401", "403"} <= responses.keys()
            if "{threadId}" in path:
                assert "404" in responses
            if path.endswith("/stream"):
                assert {"400", "409", "503"} <= responses.keys()
            for status, response in responses.items():
                if status != "200":
                    assert response["content"]["application/json"]["schema"] == {
                        "$ref": "#/components/schemas/ErrorResponse"
                    }
            content = responses["200"]["content"]
            if path.endswith("/stream"):
                assert set(content) == {"text/event-stream"}
                continue
            model = definitions[content["application/json"]["schema"]["$ref"].rsplit("/", 1)[1]]
            assert set(model["required"]) == {"code", "message", "data", "meta"}
            data = model["properties"]["data"]
            if path.endswith("/{threadId}") and operation is methods.get("get"):
                assert {item["$ref"].split("/")[-1] for item in data["anyOf"]} == {
                    "ThreadDetail",
                    "TimelinePage",
                }
            elif path.endswith("/canvases/{surfaceId}") and operation is methods.get("patch"):
                assert {item["$ref"].split("/")[-1] for item in data["anyOf"]} == {
                    "Canvas",
                    "CanvasInfo",
                }
            else:
                assert data.keys() & {"$ref", "type"}
    assert definitions["StreamInput"]["properties"]["messages"]["maxItems"] == 1
    assert definitions["ForwardedProps"]["additionalProperties"] is False
    detail = definitions["ThreadDetail"]["properties"]
    assert detail["referencedSurfaces"]["items"]["$ref"] == "#/components/schemas/SurfaceSnapshot"
    assert set(definitions["SurfaceSnapshot"]["properties"]) == {"surfaceId", "operations"}
    timeline = detail["timeline"]["items"]
    assert set(timeline["discriminator"]["mapping"]) == {
        "message",
        "form_reply",
        "decision",
        "question",
        "tool_call",
        "tool_result",
    }


def test_thread_controls_identify_the_window_and_expose_only_thread_level_state():
    schema = create_app().openapi()
    paths = schema["paths"]
    root = "/api/agent/v1/threads/{threadId}"
    for path in ("/runs/stream", "/steer", "/stop", ""):
        operation = paths[root + path]["post" if path else "get"]
        (header,) = [p for p in operation["parameters"] if p["name"] == "X-Window-Id"]
        assert header["required"] is bool(path) and header["in"] == "header"
    assert all("{runId}" not in path for path in paths)
    definitions = schema["components"]["schemas"]
    assert set(definitions["StopResult"]["properties"]) == {"cancelled"}
    assert set(definitions["SteerResult"]["properties"]) == {"messageId"}
    assert set(definitions["ExecutionState"]["enum"]) == {"idle", "running", "waiting"}
    assert {"executionState", "isInitiator"} <= set(definitions["ThreadDetail"]["required"])
    assert "runId" not in definitions["PendingInterrupt"]["properties"]


def test_only_account_clear_is_exposed_for_memories_and_history_supports_image_parts():
    document = create_app().openapi()
    paths = {
        path: set(methods) for path, methods in document["paths"].items() if "/memories" in path
    }
    assert paths == {"/api/agent/v1/memories": {"delete"}}
    content = document["components"]["schemas"]["MessageItem"]["properties"]["content"]
    text, parts = content["anyOf"]
    assert text["type"] == "string" and parts["type"] == "array"
    assert {p["$ref"].split("/")[-1] for p in parts["items"]["anyOf"]} == {"TextPart", "ImagePart"}


def test_openapi_declares_route_parameters_and_bearer_authentication():
    schema = create_app().openapi()
    schemes = schema["components"]["securitySchemes"]
    for path, methods in schema["paths"].items():
        names = set(re.findall(r"{(\w+)}", path))
        for operation in methods.values():
            params = [item for item in operation.get("parameters", []) if item["in"] == "path"]
            assert {item["name"] for item in params} == names, path
            assert all(item["required"] for item in params)
            if path.endswith("/health"):
                assert not operation.get("security")
                continue
            [requirement] = operation["security"]
            [scheme] = requirement
            assert schemes[scheme]["scheme"] == "bearer"
            assert schemes[scheme]["bearerFormat"] == "JWT"
    assert "pattern" in schema["components"]["schemas"]["StreamInput"]["properties"]["runId"]
