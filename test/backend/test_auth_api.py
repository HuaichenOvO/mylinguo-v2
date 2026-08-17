"""验证登录接口、Bearer 鉴权依赖和用户资料的所有权校验。"""

import asyncio
from typing import Optional

from fastapi.testclient import TestClient
from sqlalchemy import select

from app import tokens
from app.database import SessionLocal
from app.models import User
from app.schemas import UserResponse


LOGIN_URL = "/api/auth/login"
USERS_URL = "/api/users"
ME_URL = "/api/users/me"
PASSWORD = "correct horse battery staple"


def _register(client: TestClient, username: str = "Alice") -> int:
    response = client.post(
        USERS_URL,
        json={"username": username, "password": PASSWORD},
    )
    assert response.status_code == 201
    return response.json()["id"]


def _login(client: TestClient, username: str = "Alice") -> str:
    response = client.post(
        LOGIN_URL,
        json={"username": username, "password": PASSWORD},
    )
    assert response.status_code == 200, response.text
    return response.json()["access_token"]


def _auth(token: str) -> dict:
    return {"Authorization": f"Bearer {token}"}


def _deactivate(user_id: int) -> None:
    async def scenario() -> None:
        async with SessionLocal() as session:
            user = await session.get(User, user_id)
            user.is_active = False
            await session.commit()

    asyncio.run(scenario())


def test_login_returns_bearer_token_for_valid_credentials(client: TestClient) -> None:
    user_id = _register(client)

    response = client.post(
        LOGIN_URL,
        json={"username": "Alice", "password": PASSWORD},
    )

    assert response.status_code == 200
    body = response.json()
    assert body["token_type"] == "bearer"
    assert body["expires_in"] == tokens.DEFAULT_TTL_SECONDS
    assert tokens.decode_access_token(body["access_token"]) == user_id


def test_login_accepts_username_case_insensitively(client: TestClient) -> None:
    _register(client, "Alice")

    response = client.post(
        LOGIN_URL,
        json={"username": "ALICE", "password": PASSWORD},
    )

    assert response.status_code == 200


def test_login_response_never_exposes_password_fields(client: TestClient) -> None:
    _register(client)

    body = client.post(
        LOGIN_URL,
        json={"username": "Alice", "password": PASSWORD},
    ).json()

    assert set(body) == {"access_token", "token_type", "expires_in"}


def test_login_rejects_wrong_password_and_unknown_user_identically(
    client: TestClient,
) -> None:
    _register(client, "Alice")

    wrong_password = client.post(
        LOGIN_URL,
        json={"username": "Alice", "password": "another password"},
    )
    unknown_user = client.post(
        LOGIN_URL,
        json={"username": "Nobody", "password": PASSWORD},
    )

    assert wrong_password.status_code == 401
    assert unknown_user.status_code == 401
    assert wrong_password.json() == unknown_user.json()


def test_login_rejects_malformed_username_with_401_not_422(client: TestClient) -> None:
    """登录不能用 422 区分“用户名格式不合法”和“凭据错误”，否则可枚举用户名。"""
    _register(client, "Alice")

    for username in ("bad name", "a", "bad/name", "alice@example.com"):
        response = client.post(
            LOGIN_URL,
            json={"username": username, "password": PASSWORD},
        )
        assert response.status_code == 401, username


def test_login_rejects_deactivated_account(client: TestClient) -> None:
    user_id = _register(client)
    _deactivate(user_id)

    response = client.post(
        LOGIN_URL,
        json={"username": "Alice", "password": PASSWORD},
    )

    assert response.status_code == 403


def test_login_rejects_missing_fields_and_unknown_fields(client: TestClient) -> None:
    invalid_payloads = [
        {"username": "Alice"},
        {"password": PASSWORD},
        {},
        {"username": "Alice", "password": PASSWORD, "remember": True},
    ]

    for payload in invalid_payloads:
        response = client.post(LOGIN_URL, json=payload)
        assert response.status_code == 422, payload


def test_get_me_returns_authenticated_user(client: TestClient) -> None:
    user_id = _register(client)
    token = _login(client)

    response = client.get(ME_URL, headers=_auth(token))

    assert response.status_code == 200
    user = UserResponse.model_validate(response.json())
    assert user.id == user_id
    assert user.username == "Alice"


def test_protected_endpoint_rejects_missing_or_invalid_credentials(
    client: TestClient,
) -> None:
    _register(client)
    expired, _ = tokens.create_access_token(1, ttl_seconds=-1)

    unauthorized_requests = [
        {},
        {"Authorization": "Bearer not-a-jwt"},
        {"Authorization": f"Bearer {expired}"},
        {"Authorization": "Basic YWxpY2U6c2VjcmV0"},
        {"Authorization": "Bearer"},
        {"Authorization": ""},
    ]

    for headers in unauthorized_requests:
        response = client.get(ME_URL, headers=headers)
        assert response.status_code == 401, headers
        assert response.headers["www-authenticate"].startswith("Bearer")


def test_protected_endpoint_rejects_token_of_deleted_user(client: TestClient) -> None:
    user_id = _register(client)
    token = _login(client)

    async def delete_user() -> None:
        async with SessionLocal() as session:
            await session.delete(await session.get(User, user_id))
            await session.commit()

    asyncio.run(delete_user())

    assert client.get(ME_URL, headers=_auth(token)).status_code == 401


def test_protected_endpoint_rejects_token_of_deactivated_user(
    client: TestClient,
) -> None:
    user_id = _register(client)
    token = _login(client)
    _deactivate(user_id)

    assert client.get(ME_URL, headers=_auth(token)).status_code == 403


def test_update_user_requires_authentication(client: TestClient) -> None:
    user_id = _register(client)

    response = client.patch(f"{USERS_URL}/{user_id}", json={"username": "Alicia"})

    assert response.status_code == 401


def test_update_user_allows_owner(client: TestClient) -> None:
    user_id = _register(client)
    token = _login(client)

    response = client.patch(
        f"{USERS_URL}/{user_id}",
        json={"username": "Alicia"},
        headers=_auth(token),
    )

    assert response.status_code == 200
    assert response.json()["username"] == "Alicia"


def test_update_user_forbids_modifying_another_account(client: TestClient) -> None:
    _register(client, "Alice")
    bob_id = _register(client, "Bob")
    alice_token = _login(client, "Alice")

    response = client.patch(
        f"{USERS_URL}/{bob_id}",
        json={"username": "Hijacked"},
        headers=_auth(alice_token),
    )

    assert response.status_code == 403

    stored = _load_username(bob_id)
    assert stored == "Bob"


def test_update_user_returns_403_not_404_for_unknown_target(
    client: TestClient,
) -> None:
    """越权与不存在都返回 403，避免通过状态码探测 user_id 是否存在。"""
    _register(client, "Alice")
    token = _login(client, "Alice")

    response = client.patch(
        f"{USERS_URL}/99999",
        json={"username": "Ghost"},
        headers=_auth(token),
    )

    assert response.status_code == 403


def test_register_stays_public(client: TestClient) -> None:
    """注册接口不能要求鉴权，否则没有人能创建第一个账号。"""
    response = client.post(
        USERS_URL,
        json={"username": "Alice", "password": PASSWORD},
    )

    assert response.status_code == 201


def _load_username(user_id: int) -> Optional[str]:
    async def query() -> Optional[str]:
        async with SessionLocal() as session:
            return await session.scalar(
                select(User.username).where(User.id == user_id)
            )

    return asyncio.run(query())
