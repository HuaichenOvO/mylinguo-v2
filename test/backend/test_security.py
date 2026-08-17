"""验证密码哈希工具的单向性、随机盐和校验行为。"""

import asyncio
import time

import pytest

from app.security import (
    hash_password,
    hash_password_async,
    verify_password,
    verify_password_async,
)


PLAIN_PASSWORD = "correct horse battery staple"


def test_hash_password_returns_argon2id_phc_string() -> None:
    hashed = hash_password(PLAIN_PASSWORD)

    assert hashed.startswith("$argon2id$")
    assert PLAIN_PASSWORD not in hashed
    assert len(hashed) <= 255


def test_hash_password_uses_random_salt_for_identical_passwords() -> None:
    first = hash_password(PLAIN_PASSWORD)
    second = hash_password(PLAIN_PASSWORD)

    assert first != second
    assert verify_password(PLAIN_PASSWORD, first)
    assert verify_password(PLAIN_PASSWORD, second)


def test_verify_password_rejects_wrong_password() -> None:
    hashed = hash_password(PLAIN_PASSWORD)

    assert not verify_password("wrong password", hashed)
    assert not verify_password("", hashed)


def test_verify_password_rejects_malformed_hash_without_raising() -> None:
    assert not verify_password(PLAIN_PASSWORD, "not-a-hash")
    assert not verify_password(PLAIN_PASSWORD, "")


def test_hash_password_rejects_empty_password() -> None:
    with pytest.raises(ValueError):
        hash_password("")


def test_async_wrappers_match_synchronous_behaviour() -> None:
    async def scenario() -> None:
        hashed = await hash_password_async(PLAIN_PASSWORD)

        assert hashed.startswith("$argon2id$")
        assert await verify_password_async(PLAIN_PASSWORD, hashed)
        assert not await verify_password_async("wrong password", hashed)

    asyncio.run(scenario())


def test_async_hashing_keeps_the_event_loop_responsive() -> None:
    """Argon2 必须在线程池中执行，否则单次登录会让整个 worker 停摆。"""

    async def scenario() -> float:
        stalls = []

        async def watchdog() -> None:
            while True:
                before = time.perf_counter()
                await asyncio.sleep(0)
                stalls.append(time.perf_counter() - before)

        observer = asyncio.ensure_future(watchdog())
        await asyncio.gather(*(hash_password_async(PLAIN_PASSWORD) for _ in range(4)))
        observer.cancel()
        return max(stalls)

    longest_stall = asyncio.run(scenario())
    assert longest_stall < 0.05, f"事件循环被阻塞 {longest_stall:.3f}s"
