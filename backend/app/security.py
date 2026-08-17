"""Password hashing helpers built on Argon2id.

The database only ever stores the PHC hash string produced here. Clients send
the plain password over TLS and the server hashes it for comparison; clients
must never hash the password themselves, because a client-side hash would
become an equivalent credential.
"""

from argon2 import PasswordHasher
from argon2.exceptions import Argon2Error, InvalidHashError
from starlette.concurrency import run_in_threadpool


MAX_PASSWORD_LENGTH = 128

_hasher = PasswordHasher()


def hash_password(plain_password: str) -> str:
    """Return the Argon2id PHC string for a plain password."""
    if not plain_password:
        raise ValueError("Password must not be empty")
    if len(plain_password) > MAX_PASSWORD_LENGTH:
        raise ValueError(
            f"Password must not exceed {MAX_PASSWORD_LENGTH} characters"
        )
    return _hasher.hash(plain_password)


def verify_password(plain_password: str, password_hash: str) -> bool:
    """Report whether a plain password matches a stored hash.

    Any mismatch, malformed hash or empty input is reported as a failed
    verification instead of raising, so callers can treat every rejected login
    the same way.
    """
    if not plain_password or not password_hash:
        return False
    try:
        return _hasher.verify(password_hash, plain_password)
    except (Argon2Error, InvalidHashError):
        return False


# Argon2 is deliberately expensive (64 MiB, 3 passes by default). Calling it
# directly from an async route would block the event loop for the whole
# duration, so every request in the worker — including /health — would queue
# behind a single login. Async callers must use the wrappers below.


async def hash_password_async(plain_password: str) -> str:
    """Hash a password without blocking the event loop."""
    return await run_in_threadpool(hash_password, plain_password)


async def verify_password_async(plain_password: str, password_hash: str) -> bool:
    """Verify a password without blocking the event loop."""
    return await run_in_threadpool(verify_password, plain_password, password_hash)
