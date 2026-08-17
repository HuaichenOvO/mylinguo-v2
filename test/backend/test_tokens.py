"""验证 JWT 访问令牌的签发、校验、过期和密钥缺失行为。"""

import os
from datetime import datetime, timedelta, timezone

import jwt
import pytest

from app import tokens


def test_create_access_token_round_trip() -> None:
    token, expires_in = tokens.create_access_token(42)

    assert expires_in == tokens.DEFAULT_TTL_SECONDS
    assert tokens.decode_access_token(token) == 42


def test_create_access_token_accepts_custom_ttl() -> None:
    token, expires_in = tokens.create_access_token(42, ttl_seconds=60)

    assert expires_in == 60
    assert tokens.decode_access_token(token) == 42


def test_decode_access_token_rejects_expired_token() -> None:
    token, _ = tokens.create_access_token(42, ttl_seconds=-1)

    assert tokens.decode_access_token(token) is None


def test_decode_access_token_rejects_token_signed_with_other_key() -> None:
    other_key = "a-different-secret-of-sufficient-length"
    forged = jwt.encode({"sub": "42"}, other_key, algorithm=tokens.ALGORITHM)

    assert tokens.decode_access_token(forged) is None


def test_decode_access_token_rejects_unsigned_token() -> None:
    unsigned = jwt.encode({"sub": "42"}, key="", algorithm="none")

    assert tokens.decode_access_token(unsigned) is None


def test_decode_access_token_rejects_malformed_and_empty_input() -> None:
    for candidate in ("", "not-a-jwt", "a.b.c"):
        assert tokens.decode_access_token(candidate) is None


def _sign(payload: dict) -> str:
    return jwt.encode(
        payload,
        os.environ["JWT_SECRET_KEY"],
        algorithm=tokens.ALGORITHM,
    )


def test_decode_access_token_rejects_non_integer_subject() -> None:
    for subject in ("alice", "", None, " 1 ", "+1", "1.0", "０１"):
        assert tokens.decode_access_token(_sign({"sub": subject})) is None


def test_decode_access_token_requires_expiry_claim() -> None:
    """缺少 exp 的令牌必须拒绝，否则等于一张永久凭据。"""
    assert tokens.decode_access_token(_sign({"sub": "1"})) is None


def test_decode_access_token_requires_subject_claim() -> None:
    expires_at = datetime.now(timezone.utc) + timedelta(seconds=60)

    assert tokens.decode_access_token(_sign({"exp": expires_at})) is None


def test_token_operations_require_configured_secret_key() -> None:
    original = os.environ.pop("JWT_SECRET_KEY")
    try:
        with pytest.raises(RuntimeError, match="JWT_SECRET_KEY"):
            tokens.create_access_token(42)
    finally:
        os.environ["JWT_SECRET_KEY"] = original


def test_ensure_secret_key_configured_guards_application_startup() -> None:
    original = os.environ.pop("JWT_SECRET_KEY")
    try:
        with pytest.raises(RuntimeError, match="JWT_SECRET_KEY"):
            tokens.ensure_secret_key_configured()
    finally:
        os.environ["JWT_SECRET_KEY"] = original

    tokens.ensure_secret_key_configured()


def test_token_operations_reject_short_secret_key() -> None:
    original = os.environ["JWT_SECRET_KEY"]
    os.environ["JWT_SECRET_KEY"] = "a" * (tokens.MIN_SECRET_KEY_LENGTH - 1)
    try:
        with pytest.raises(RuntimeError, match="at least"):
            tokens.create_access_token(42)
    finally:
        os.environ["JWT_SECRET_KEY"] = original
