"""验证用户注册与资料修改接口的响应契约、唯一性冲突和参数校验。"""

import asyncio
from typing import Optional

import pytest
from fastapi import HTTPException
from fastapi.testclient import TestClient
from sqlalchemy import select

from app.database import SessionLocal
from app.models import User
from app.routers.users import _commit
from app.schemas import UserResponse
from app.security import MAX_PASSWORD_LENGTH, verify_password


REGISTER_URL = "/api/users"


def _register_payload(
    username: str = "Alice",
    password: str = "correct horse battery staple",
    email: Optional[str] = None,
    phone: Optional[str] = None,
) -> dict:
    payload = {"username": username, "password": password}
    if email is not None:
        payload["email"] = email
    if phone is not None:
        payload["phone"] = phone
    return payload


def _load_user(user_id: int) -> Optional[User]:
    async def query() -> Optional[User]:
        async with SessionLocal() as session:
            return await session.scalar(select(User).where(User.id == user_id))

    return asyncio.run(query())


def _register_and_login(
    client: TestClient,
    username: str = "Alice",
    **payload_kwargs: object,
) -> tuple[int, dict]:
    """注册一个账号并返回其 id 与可直接使用的 Authorization 头。"""
    created = client.post(
        REGISTER_URL,
        json=_register_payload(username, **payload_kwargs),
    )
    assert created.status_code == 201, created.text

    password = payload_kwargs.get("password", "correct horse battery staple")
    logged_in = client.post(
        "/api/auth/login",
        json={"username": username, "password": password},
    )
    assert logged_in.status_code == 200, logged_in.text
    token = logged_in.json()["access_token"]
    return created.json()["id"], {"Authorization": f"Bearer {token}"}


def test_register_creates_user_and_hides_password_hash(client: TestClient) -> None:
    response = client.post(
        REGISTER_URL,
        json=_register_payload(email="Alice@Example.COM", phone="+8613800138000"),
    )

    assert response.status_code == 201
    body = response.json()
    assert "password" not in body
    assert "password_hash" not in body

    user = UserResponse.model_validate(body)
    assert user.id > 0
    assert user.username == "Alice"
    assert user.email == "alice@example.com"
    assert user.phone == "+8613800138000"
    assert user.avatar_object_key is None
    assert user.is_active is True


def test_register_stores_hashed_password_only(client: TestClient) -> None:
    password = "correct horse battery staple"
    response = client.post(REGISTER_URL, json=_register_payload(password=password))
    assert response.status_code == 201

    stored = _load_user(response.json()["id"])
    assert stored is not None
    assert stored.password_hash != password
    assert password not in stored.password_hash
    assert verify_password(password, stored.password_hash)
    assert not verify_password("another password", stored.password_hash)


def test_register_normalizes_username_and_leaves_avatar_null(
    client: TestClient,
) -> None:
    response = client.post(REGISTER_URL, json=_register_payload(username="  Alice  "))
    assert response.status_code == 201

    stored = _load_user(response.json()["id"])
    assert stored is not None
    assert stored.username == "Alice"
    assert stored.username_normalized == "alice"
    assert stored.avatar_object_key is None


def test_register_allows_missing_email_and_phone(client: TestClient) -> None:
    response = client.post(REGISTER_URL, json=_register_payload())

    assert response.status_code == 201
    body = response.json()
    assert body["email"] is None
    assert body["phone"] is None


def test_register_rejects_duplicate_username_ignoring_case(
    client: TestClient,
) -> None:
    assert client.post(REGISTER_URL, json=_register_payload("Alice")).status_code == 201

    response = client.post(REGISTER_URL, json=_register_payload("alice"))

    assert response.status_code == 409
    assert "username" in response.json()["detail"]


def test_register_rejects_duplicate_email_and_phone(client: TestClient) -> None:
    first = _register_payload(
        "Alice",
        email="alice@example.com",
        phone="+8613800138000",
    )
    assert client.post(REGISTER_URL, json=first).status_code == 201

    duplicate_email = client.post(
        REGISTER_URL,
        json=_register_payload("Bob", email="ALICE@example.com"),
    )
    assert duplicate_email.status_code == 409
    assert "email" in duplicate_email.json()["detail"]

    duplicate_phone = client.post(
        REGISTER_URL,
        json=_register_payload("Carol", phone="+8613800138000"),
    )
    assert duplicate_phone.status_code == 409
    assert "phone" in duplicate_phone.json()["detail"]


def test_register_allows_multiple_users_without_email_or_phone(
    client: TestClient,
) -> None:
    assert client.post(REGISTER_URL, json=_register_payload("Alice")).status_code == 201
    assert client.post(REGISTER_URL, json=_register_payload("Bob")).status_code == 201


def test_register_rejects_invalid_input(client: TestClient) -> None:
    invalid_payloads = [
        _register_payload(username="ab"),
        _register_payload(username="bad name"),
        _register_payload(username="bad/name"),
        _register_payload(username="a" * 33),
        _register_payload(password="short"),
        _register_payload(email="not-an-email"),
        _register_payload(phone="13800138000"),
        {"password": "correct horse battery staple"},
        {"username": "Alice"},
    ]

    for payload in invalid_payloads:
        response = client.post(REGISTER_URL, json=payload)
        assert response.status_code == 422, payload


def test_update_user_changes_username_email_and_phone(client: TestClient) -> None:
    user_id, auth = _register_and_login(client, "Alice")

    response = client.patch(
        f"{REGISTER_URL}/{user_id}",
        json={
            "username": "Alicia",
            "email": "Alicia@Example.com",
            "phone": "+8613900139000",
        },
        headers=auth,
    )

    assert response.status_code == 200
    user = UserResponse.model_validate(response.json())
    assert user.username == "Alicia"
    assert user.email == "alicia@example.com"
    assert user.phone == "+8613900139000"

    stored = _load_user(user_id)
    assert stored is not None
    assert stored.username_normalized == "alicia"


def test_update_user_applies_only_provided_fields(client: TestClient) -> None:
    user_id, auth = _register_and_login(client, "Alice", email="alice@example.com")

    response = client.patch(
        f"{REGISTER_URL}/{user_id}",
        json={"phone": "+8613900139000"},
        headers=auth,
    )

    assert response.status_code == 200
    body = response.json()
    assert body["username"] == "Alice"
    assert body["email"] == "alice@example.com"
    assert body["phone"] == "+8613900139000"


def test_update_user_can_clear_email_and_phone(client: TestClient) -> None:
    user_id, auth = _register_and_login(
        client,
        "Alice",
        email="alice@example.com",
        phone="+8613800138000",
    )

    response = client.patch(
        f"{REGISTER_URL}/{user_id}",
        json={"email": None, "phone": None},
        headers=auth,
    )

    assert response.status_code == 200
    body = response.json()
    assert body["email"] is None
    assert body["phone"] is None


def test_update_user_keeps_password_unchanged(client: TestClient) -> None:
    password = "correct horse battery staple"
    user_id, auth = _register_and_login(client, "Alice", password=password)
    original_hash = _load_user(user_id).password_hash

    updated = client.patch(
        f"{REGISTER_URL}/{user_id}",
        json={"username": "Alicia"},
        headers=auth,
    )
    assert updated.status_code == 200

    stored = _load_user(user_id)
    assert stored is not None
    assert stored.password_hash == original_hash
    assert verify_password(password, stored.password_hash)


def test_update_user_rejects_conflicting_values(client: TestClient) -> None:
    client.post(
        REGISTER_URL,
        json=_register_payload("Alice", email="alice@example.com", phone="+8613800138000"),
    )
    bob_id, bob_auth = _register_and_login(client, "Bob")

    conflicts = [
        ({"username": "alice"}, "username"),
        ({"email": "alice@example.com"}, "email"),
        ({"phone": "+8613800138000"}, "phone"),
    ]
    for payload, field in conflicts:
        response = client.patch(
            f"{REGISTER_URL}/{bob_id}",
            json=payload,
            headers=bob_auth,
        )
        assert response.status_code == 409, payload
        assert field in response.json()["detail"]


def test_update_user_allows_rewriting_own_values(client: TestClient) -> None:
    user_id, auth = _register_and_login(client, "Alice", email="alice@example.com")

    response = client.patch(
        f"{REGISTER_URL}/{user_id}",
        json={"username": "Alice", "email": "alice@example.com"},
        headers=auth,
    )

    assert response.status_code == 200


def test_update_user_rejects_invalid_input(client: TestClient) -> None:
    user_id, auth = _register_and_login(client, "Alice")

    invalid_payloads = [
        {"username": "ab"},
        {"username": "bad name"},
        {"email": "not-an-email"},
        {"phone": "13800138000"},
        {"password": "correct horse battery staple"},
        {"avatar_object_key": "users/1/avatar.webp"},
    ]
    for payload in invalid_payloads:
        response = client.patch(
            f"{REGISTER_URL}/{user_id}",
            json=payload,
            headers=auth,
        )
        assert response.status_code == 422, payload


def test_update_user_rejects_zero_and_negative_ids(client: TestClient) -> None:
    _, auth = _register_and_login(client, "Alice")

    for user_id in (0, -1):
        response = client.patch(
            f"{REGISTER_URL}/{user_id}",
            json={"username": "Alice"},
            headers=auth,
        )
        assert response.status_code == 422


def test_register_accepts_password_at_length_limit(client: TestClient) -> None:
    at_limit = client.post(
        REGISTER_URL,
        json=_register_payload("Alice", password="a" * MAX_PASSWORD_LENGTH),
    )
    over_limit = client.post(
        REGISTER_URL,
        json=_register_payload("Bob", password="a" * (MAX_PASSWORD_LENGTH + 1)),
    )

    assert at_limit.status_code == 201
    assert over_limit.status_code == 422


def test_validation_errors_never_echo_the_submitted_password(
    client: TestClient,
) -> None:
    """422 响应体不能回显请求内容，否则明文密码会进错误日志与崩溃上报。"""
    secret = "a-real-looking-password"
    too_short = "tinypw"
    requests = [
        (REGISTER_URL, {"password": secret}),
        (REGISTER_URL, {"username": "Alice", "password": too_short}),
        (REGISTER_URL, {"username": "bad name", "password": secret}),
        ("/api/auth/login", {"password": secret}),
        ("/api/auth/login", {}),
    ]

    for url, payload in requests:
        response = client.post(url, json=payload)
        assert response.status_code == 422, payload
        body = response.text
        assert secret not in body, (url, payload)
        assert too_short not in body, (url, payload)
        for error in response.json()["detail"]:
            assert set(error) <= {"type", "loc", "msg"}, error


def test_update_validation_errors_never_echo_request_body(
    client: TestClient,
) -> None:
    user_id, auth = _register_and_login(client, "Alice")

    response = client.patch(
        f"{REGISTER_URL}/{user_id}",
        json={"email": "not-an-email", "phone": "13800138000"},
        headers=auth,
    )

    assert response.status_code == 422
    assert "not-an-email" not in response.text
    assert "13800138000" not in response.text


def test_update_user_does_not_persist_changes_when_a_later_field_conflicts(
    client: TestClient,
) -> None:
    """同一请求内前面的字段合法、后面的字段冲突时，不能留下半提交的结果。"""
    client.post(
        REGISTER_URL,
        json=_register_payload("Alice", email="alice@example.com"),
    )
    bob_id, bob_auth = _register_and_login(client, "Bob")

    response = client.patch(
        f"{REGISTER_URL}/{bob_id}",
        json={"username": "Bobby", "email": "alice@example.com"},
        headers=bob_auth,
    )

    assert response.status_code == 409
    assert "email" in response.json()["detail"]

    stored = _load_user(bob_id)
    assert stored is not None
    assert stored.username == "Bob"
    assert stored.username_normalized == "bob"


def test_commit_translates_lost_unique_race_into_conflict() -> None:
    """并发下两个请求可能同时通过预检查，落库冲突必须仍然返回 409。"""

    async def scenario() -> None:
        async with SessionLocal() as session:
            session.add(
                User(
                    username="Alice",
                    username_normalized="alice",
                    password_hash="$argon2id$placeholder",
                    email="alice@example.com",
                )
            )
            await session.commit()

        for duplicate, field in (
            ({"username": "Alice", "username_normalized": "alice"}, "username"),
            (
                {
                    "username": "Bob",
                    "username_normalized": "bob",
                    "email": "alice@example.com",
                },
                "email",
            ),
        ):
            async with SessionLocal() as session:
                session.add(User(password_hash="$argon2id$placeholder", **duplicate))
                with pytest.raises(HTTPException) as raised:
                    await _commit(session)
                assert raised.value.status_code == 409
                assert field in raised.value.detail

    asyncio.run(scenario())
