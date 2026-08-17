"""验证命令行在缺少 JWT_SECRET_KEY 时自动生成，且不覆盖已有配置。"""

import os
from typing import Iterator

import pytest

from app.cli import ensure_jwt_secret_key
from app.tokens import MIN_SECRET_KEY_LENGTH, SECRET_KEY_VARIABLE


@pytest.fixture
def restored_secret_key() -> Iterator[None]:
    """临时移除测试用密钥，结束后恢复，避免影响其他测试。"""
    original = os.environ.pop(SECRET_KEY_VARIABLE, None)
    try:
        yield
    finally:
        os.environ.pop(SECRET_KEY_VARIABLE, None)
        if original is not None:
            os.environ[SECRET_KEY_VARIABLE] = original


def test_generates_a_usable_secret_key_when_unset(
    restored_secret_key: None,
) -> None:
    generated = ensure_jwt_secret_key()

    assert generated is True
    assert len(os.environ[SECRET_KEY_VARIABLE]) >= MIN_SECRET_KEY_LENGTH


def test_generated_secret_keys_differ_between_runs(
    restored_secret_key: None,
) -> None:
    ensure_jwt_secret_key()
    first = os.environ.pop(SECRET_KEY_VARIABLE)
    ensure_jwt_secret_key()

    assert os.environ[SECRET_KEY_VARIABLE] != first


def test_keeps_an_existing_secret_key(restored_secret_key: None) -> None:
    configured = "a-deliberately-configured-secret-key-value"
    os.environ[SECRET_KEY_VARIABLE] = configured

    generated = ensure_jwt_secret_key()

    assert generated is False
    assert os.environ[SECRET_KEY_VARIABLE] == configured


def test_replaces_a_secret_key_that_is_too_short(
    restored_secret_key: None,
) -> None:
    """过短的密钥会让服务启动即失败，等同于未配置，应当替换掉。"""
    os.environ[SECRET_KEY_VARIABLE] = "too-short"

    generated = ensure_jwt_secret_key()

    assert generated is True
    assert len(os.environ[SECRET_KEY_VARIABLE]) >= MIN_SECRET_KEY_LENGTH
