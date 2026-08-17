"""Shared FastAPI dependencies for authenticated routes."""

from typing import Annotated

from fastapi import Depends, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy.ext.asyncio import AsyncSession

from .database import get_session
from .models import User
from .tokens import decode_access_token


SessionDependency = Annotated[AsyncSession, Depends(get_session)]

# auto_error=False keeps a missing or non-Bearer header out of HTTPBearer's own
# 403 response, so every unauthenticated case below answers 401 instead.
_bearer_scheme = HTTPBearer(auto_error=False)
BearerCredentials = Annotated[
    HTTPAuthorizationCredentials, Depends(_bearer_scheme)
]

def _unauthenticated() -> HTTPException:
    """Build a fresh exception per request.

    A module-level instance would retain the failing request's traceback, and
    with it the bearer token and that request's AsyncSession, for the lifetime
    of the process.
    """
    return HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        detail="Invalid or missing access token",
        headers={"WWW-Authenticate": "Bearer"},
    )


def _deactivated() -> HTTPException:
    return HTTPException(
        status_code=status.HTTP_403_FORBIDDEN,
        detail="This account is deactivated",
    )


async def get_current_user(
    session: SessionDependency,
    credentials: BearerCredentials = None,
) -> User:
    """Resolve the caller from the Bearer token.

    Raises 401 when the token is absent, malformed, expired or points at a user
    that no longer exists, and 403 when the account is deactivated.
    """
    if credentials is None or not credentials.credentials:
        raise _unauthenticated()

    user_id = decode_access_token(credentials.credentials)
    if user_id is None:
        raise _unauthenticated()

    user = await session.get(User, user_id)
    if user is None:
        raise _unauthenticated()
    if not user.is_active:
        raise _deactivated()
    return user


CurrentUser = Annotated[User, Depends(get_current_user)]
