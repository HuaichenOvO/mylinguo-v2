"""测试旧版 KeyValue API 的正常流程和参数校验。"""

from fastapi.testclient import TestClient


def test_key_value_create_read_and_update(client: TestClient) -> None:
    created = client.put("/api/items/greeting", json={"value": "你好"})
    fetched = client.get("/api/items/greeting")
    updated = client.put("/api/items/greeting", json={"value": "已更新"})

    assert created.status_code == 200
    assert created.json() == {
        "key": "greeting",
        "value": "你好",
        "created": True,
    }
    assert fetched.status_code == 200
    assert fetched.json() == {"key": "greeting", "value": "你好"}
    assert updated.status_code == 200
    assert updated.json()["created"] is False
    assert updated.json()["value"] == "已更新"


def test_key_value_errors_are_explicit(client: TestClient) -> None:
    assert client.get("/api/items/missing").status_code == 404
    assert client.put("/api/items/empty", json={"value": ""}).status_code == 422
