"""Stateless JWT access tokens.

MVP uses a signed token with no server-side record, so a token stays valid
until it expires. Revoking a single token, forcing a logout or invalidating
tokens after a password change is therefore not possible without adding a
denylist; see `docs/memory/backend-user.md` for that trade-off.
"""

import os
from datetime import datetime, timedelta, timezone
from typing import Optional

import jwt


ALGORITHM = "HS256"
SECRET_KEY_VARIABLE = "JWT_SECRET_KEY"
# RFC 7518 section 3.2 requires an HMAC key at least as long as the hash output.
MIN_SECRET_KEY_LENGTH = 32
DEFAULT_TTL_SECONDS = 30 * 24 * 60 * 60


def _secret_key() -> str:
    """Return the signing key, refusing to fall back to a hardcoded default."""
    secret = os.getenv(SECRET_KEY_VARIABLE)
    if not secret:
        raise RuntimeError(
            f"{SECRET_KEY_VARIABLE} is not configured; "
            "set it to a long random value before issuing access tokens"
        )
    if len(secret) < MIN_SECRET_KEY_LENGTH:
        raise RuntimeError(
            f"{SECRET_KEY_VARIABLE} must be at least "
            f"{MIN_SECRET_KEY_LENGTH} characters long"
        )
    return secret


def ensure_secret_key_configured() -> None:
    """Fail fast at startup instead of answering 500 on the first login."""
    _secret_key()


def create_access_token(
    user_id: int,
    ttl_seconds: Optional[int] = None,
) -> tuple[str, int]:
    """Return a signed token for a user and its lifetime in seconds."""
    lifetime = DEFAULT_TTL_SECONDS if ttl_seconds is None else ttl_seconds
    issued_at = datetime.now(timezone.utc)
    payload = {
        "sub": str(user_id),
        "iat": issued_at,
        "exp": issued_at + timedelta(seconds=lifetime),
    }
    return jwt.encode(payload, _secret_key(), algorithm=ALGORITHM), lifetime


def decode_access_token(token: str) -> Optional[int]:
    """Return the user id carried by a valid token, otherwise None.

    Expired, tampered, unsigned and malformed tokens are all reported the same
    way so callers can reject every failure with a single response.
    """
    if not token:
        return None
    try:
        payload = jwt.decode(
            token,
            _secret_key(),
            algorithms=[ALGORITHM],
            # Without this a token that simply omits `exp` never expires.
            options={"require": ["exp", "sub"]},
        )
    except jwt.InvalidTokenError:
        return None

    subject = payload.get("sub")
    # Only plain decimal digits, so one account maps to exactly one `sub`
    # string. `int()` alone would also accept " 1 " and "+1".
    if not isinstance(subject, str) or not subject.isascii():
        return None
    if not subject.isdigit():
        return None
    return int(subject)
