from typing import Annotated, Optional

from fastapi import APIRouter, Depends, HTTPException, Path, status
from sqlalchemy import select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import InstrumentedAttribute

from ..database import get_session
from ..dependencies import CurrentUser
from ..models import User
from ..schemas import UserRegisterRequest, UserResponse, UserUpdateRequest
from ..security import hash_password_async


router = APIRouter(prefix="/api/users", tags=["users"])
UserId = Annotated[int, Path(gt=0, description="User ID")]
SessionDependency = Annotated[AsyncSession, Depends(get_session)]
CONSTRAINT_FIELDS = {
    "uq_users_username_normalized": "username",
    "uq_users_email": "email",
    "uq_users_phone": "phone",
}


def _normalize_username(username: str) -> str:
    return username.casefold()


def _conflict(field: str) -> HTTPException:
    return HTTPException(
        status_code=status.HTTP_409_CONFLICT,
        detail=f"This {field} is already taken",
    )


async def _assert_unique(
    session: AsyncSession,
    field: str,
    column: InstrumentedAttribute,
    value: Optional[str],
    current_user_id: Optional[int] = None,
) -> None:
    """Reject a value already bound to a different account."""
    if value is None:
        return
    statement = select(User.id).where(column == value)
    if current_user_id is not None:
        statement = statement.where(User.id != current_user_id)
    if await session.scalar(statement) is not None:
        raise _conflict(field)


async def _commit(session: AsyncSession) -> None:
    """Commit, translating a lost uniqueness race into the same 409."""
    try:
        await session.commit()
    except IntegrityError as error:
        await session.rollback()
        message = str(error.orig)
        for constraint, field in CONSTRAINT_FIELDS.items():
            if constraint in message or f"users.{field}" in message:
                raise _conflict(field) from error
        raise


@router.post(
    "",
    response_model=UserResponse,
    status_code=status.HTTP_201_CREATED,
    summary="注册用户",
    description=(
        "创建账号并返回新的 user id。密码以明文提交，服务端使用 Argon2id "
        "哈希后只保存哈希值。email 和 phone 可选，MVP 阶段直接绑定，不做验证码校验。"
    ),
    responses={409: {"description": "用户名、邮箱或电话号码已被占用"}},
)
async def register_user(
    payload: UserRegisterRequest,
    session: SessionDependency,
) -> UserResponse:
    username_normalized = _normalize_username(payload.username)
    await _assert_unique(
        session, "username", User.username_normalized, username_normalized
    )
    await _assert_unique(session, "email", User.email, payload.email)
    await _assert_unique(session, "phone", User.phone, payload.phone)

    user = User(
        username=payload.username,
        username_normalized=username_normalized,
        password_hash=await hash_password_async(payload.password),
        email=payload.email,
        phone=payload.phone,
    )
    session.add(user)
    await _commit(session)
    await session.refresh(user)
    return UserResponse.model_validate(user)


@router.get(
    "/me",
    response_model=UserResponse,
    summary="获取当前登录用户",
    description="校验 Bearer 令牌并返回令牌所属账号，供客户端冷启动判断登录态。",
    responses={
        401: {"description": "令牌缺失、无效或已过期"},
        403: {"description": "账号已停用"},
    },
)
async def get_current_user_profile(current_user: CurrentUser) -> UserResponse:
    return UserResponse.model_validate(current_user)


@router.patch(
    "/{user_id}",
    response_model=UserResponse,
    summary="修改用户名、邮箱或电话号码",
    description=(
        "只更新请求体中出现的字段。email 和 phone 显式传 null 表示解除绑定；"
        "密码和头像不通过本接口修改。只能修改自己的账号。"
    ),
    responses={
        401: {"description": "令牌缺失、无效或已过期"},
        403: {"description": "账号已停用，或目标不是当前登录用户"},
        409: {"description": "用户名、邮箱或电话号码已被占用"},
    },
)
async def update_user(
    user_id: UserId,
    payload: UserUpdateRequest,
    session: SessionDependency,
    current_user: CurrentUser,
) -> UserResponse:
    # 目标不存在时同样返回 403，避免用状态码探测哪些 user_id 已被注册。
    if current_user.id != user_id:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="You may only modify your own account",
        )
    user = current_user

    updates = payload.model_dump(exclude_unset=True)

    if updates.get("username", "") is None:
        raise HTTPException(
            status_code=status.HTTP_422_UNPROCESSABLE_CONTENT,
            detail="username must not be null",
        )
    username_normalized = (
        _normalize_username(updates["username"]) if "username" in updates else None
    )

    # 所有唯一性检查都必须排在赋值之前。SQLAlchemy 默认开启 autoflush，先赋值再
    # 查询会把挂起的 UPDATE 提前刷进数据库，冲突就会在 _assert_unique 内部抛出
    # IntegrityError，绕过 _commit 的 409 转换而变成 500。
    if username_normalized is not None:
        await _assert_unique(
            session,
            "username",
            User.username_normalized,
            username_normalized,
            user_id,
        )
    if "email" in updates:
        await _assert_unique(session, "email", User.email, updates["email"], user_id)
    if "phone" in updates:
        await _assert_unique(session, "phone", User.phone, updates["phone"], user_id)

    if username_normalized is not None:
        user.username = updates["username"]
        user.username_normalized = username_normalized
    if "email" in updates:
        user.email = updates["email"]
    if "phone" in updates:
        user.phone = updates["phone"]

    await _commit(session)
    await session.refresh(user)
    return UserResponse.model_validate(user)
