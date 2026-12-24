from campusbridge_agent.main import create_app


def test_openapi_describes_agent_responses_and_stream():
    schema = create_app().openapi()
    definitions = schema["components"]["schemas"]
    for path, methods in schema["paths"].items():
        for operation in methods.values():
            responses = operation["responses"]
            assert "422" not in responses
            assert responses["4XX"]["content"]["application/json"]["schema"]["$ref"].endswith(
                "/ErrorResponse"
            )
            content = responses["200"]["content"]
            if path.endswith("/stream"):
                assert set(content) == {"text/event-stream"}
                continue
            model = definitions[content["application/json"]["schema"]["$ref"].rsplit("/", 1)[1]]
            assert set(model["required"]) == {"code", "message", "data", "meta"}
            assert model["properties"]["data"].keys() & {"$ref", "type"}
    timeline = definitions["ThreadDetail"]["properties"]["timeline"]["items"]
    assert set(timeline["discriminator"]["mapping"]) == {"message", "form_reply", "surface"}
