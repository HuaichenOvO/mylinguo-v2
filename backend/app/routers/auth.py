from typing import Annotated, Optional

from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from ..database import get_session
from ..models import User
from ..schemas import LoginRequest, TokenResponse
from ..security import hash_password, verify_password_async
from ..tokens import create_access_token


router = APIRouter(prefix="/api/auth", tags=["auth"])
SessionDependency = Annotated[AsyncSession, Depends(get_session)]


def _invalid_credentials() -> HTTPException:
    """Build a fresh exception per request.

    A module-level instance would keep the failing request's traceback — and
    therefore the submitted plain password — reachable for the lifetime of the
    process.
    """
    return HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        detail="Invalid username or password",
        headers={"WWW-Authenticate": "Bearer"},
    )

# Verified against this throwaway hash when no account matches, so that a
# missing username costs the same Argon2 work as a wrong password. Without it
# the response time alone reveals which usernames exist.
_ABSENT_USER_HASH = hash_password("password for a user that does not exist")


async def _find_active_user(session: AsyncSession, username: str) -> Optional[User]:
    statement = select(User).where(User.username_normalized == username.casefold())
    return await session.scalar(statement)


@router.post(
    "/login",
    response_model=TokenResponse,
    summary="用户名密码登录",
    description=(
        "使用用户名和明文密码换取 Bearer 访问令牌。MVP 只支持这一种凭据，"
        "邮箱和手机号登录留到后续版本。用户名大小写不敏感。"
    ),
    responses={
        401: {"description": "用户名或密码错误"},
        403: {"description": "账号已停用"},
    },
)
async def login(
    payload: LoginRequest,
    session: SessionDependency,
) -> TokenResponse:
    user = await _find_active_user(session, payload.username.strip())

    if user is None:
        await verify_password_async(payload.password, _ABSENT_USER_HASH)
        raise _invalid_credentials()
    if not await verify_password_async(payload.password, user.password_hash):
        raise _invalid_credentials()
    if not user.is_active:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="This account is deactivated",
        )

    access_token, expires_in = create_access_token(user.id)
    return TokenResponse(access_token=access_token, expires_in=expires_in)
