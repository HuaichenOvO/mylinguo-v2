"""检查服务元信息、健康状态、接口文档和 OpenAPI 契约。"""

from fastapi.testclient import TestClient


def test_root_health_and_docs_are_available(client: TestClient) -> None:
    root = client.get("/")
    health = client.get("/health")
    docs = client.get("/docs")
    openapi = client.get("/openapi.json")

    assert root.status_code == 200
    assert root.json()["docs"] == "/docs"
    assert health.status_code == 200
    assert health.json() == {"status": "ok"}
    assert docs.status_code == 200
    assert openapi.status_code == 200


def test_openapi_contains_expected_contract(client: TestClient) -> None:
    schema = client.get("/openapi.json").json()

    expected_paths = {
        "/api/auth/login",
        "/api/users",
        "/api/users/me",
        "/api/users/{user_id}",
        "/api/word-books",
        "/api/word-books/{word_book_id}/words",
        "/api/words/{word_id}/senses",
        "/api/feed",
    }
    assert expected_paths.issubset(schema["paths"])
    assert "phonetic" in schema["components"]["schemas"]["SenseResponse"]["required"]

    user_response = schema["components"]["schemas"]["UserResponse"]["properties"]
    assert "password" not in user_response
    assert "password_hash" not in user_response

    token_response = schema["components"]["schemas"]["TokenResponse"]["properties"]
    assert set(token_response) == {"access_token", "token_type", "expires_in"}
