from typing import Annotated, Optional

from pydantic import (
    AfterValidator,
    BaseModel,
    BeforeValidator,
    ConfigDict,
    EmailStr,
    Field,
    StringConstraints,
)

from .security import MAX_PASSWORD_LENGTH


def _strip(value: object) -> object:
    return value.strip() if isinstance(value, str) else value


def _lower(value: str) -> str:
    return value.lower()


Username = Annotated[
    str,
    BeforeValidator(_strip),
    StringConstraints(min_length=3, max_length=32, pattern=r"^[A-Za-z0-9_-]+$"),
]
Password = Annotated[
    str,
    StringConstraints(min_length=8, max_length=MAX_PASSWORD_LENGTH),
]
# 邮箱整体转小写以获得稳定的唯一性；实践中本地部分的大小写差异不用于区分账号。
Email = Annotated[EmailStr, BeforeValidator(_strip), AfterValidator(_lower)]
PhoneNumber = Annotated[
    str,
    BeforeValidator(_strip),
    StringConstraints(pattern=r"^\+[1-9]\d{7,14}$"),
]


class HealthResponse(BaseModel):
    status: str


class OrmResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)


class UserRegisterRequest(BaseModel):
    """注册请求。密码以明文提交，服务端哈希后只保存哈希值。"""

    model_config = ConfigDict(extra="forbid")

    username: Username
    password: Password
    email: Optional[Email] = None
    phone: Optional[PhoneNumber] = None


class UserUpdateRequest(BaseModel):
    """资料修改请求。未提供的字段保持不变，显式传 null 表示解除绑定。"""

    model_config = ConfigDict(extra="forbid")

    username: Optional[Username] = None
    email: Optional[Email] = None
    phone: Optional[PhoneNumber] = None


class LoginRequest(BaseModel):
    """登录请求。MVP 只支持用户名 + 密码，邮箱与手机号登录留到后续版本。

    这里刻意不复用注册用的 `Username` 与 `Password` 约束类型：登录时若因格式
    不合法返回 `422`、凭据错误返回 `401`，攻击者就能靠状态码区分「这个用户名
    不可能存在」和「存在但密码错」。因此只保留长度上限，其余一律由路由层按
    凭据错误处理。
    """

    model_config = ConfigDict(extra="forbid")

    username: Annotated[str, StringConstraints(max_length=255)]
    password: Annotated[str, StringConstraints(max_length=1024)]


class TokenResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    expires_in: int


class UserResponse(OrmResponse):
    id: int
    username: str
    email: Optional[str] = None
    phone: Optional[str] = None
    avatar_object_key: Optional[str] = None
    is_active: bool


class WordBookSummary(OrmResponse):
    id: int
    name: str
    description: Optional[str] = None


class WordSummary(OrmResponse):
    id: int
    text: str
    normalized_text: str
    language_code: str


class SenseObjectKeyResponse(OrmResponse):
    id: int
    object_key: str
    object_type: str
    mime_type: Optional[str] = None
    position: int


class SenseResponse(OrmResponse):
    id: int
    definition: str
    phonetic: str
    part_of_speech: Optional[str] = None
    example: Optional[str] = None
    position: int
    object_keys: list[SenseObjectKeyResponse] = Field(default_factory=list)


class WordBookEntryResponse(BaseModel):
    entry_id: int
    learning_definition: str
    position: int
    note: Optional[str] = None
    word: WordSummary
    senses: list[SenseResponse] = Field(default_factory=list)


class WordBookContentsResponse(BaseModel):
    word_book: WordBookSummary
    entries: list[WordBookEntryResponse] = Field(default_factory=list)


class WordSensesResponse(BaseModel):
    word: WordSummary
    senses: list[SenseResponse] = Field(default_factory=list)


class FeedSenseSummary(OrmResponse):
    id: int
    definition: str
    phonetic: str
    part_of_speech: Optional[str] = None
    example: Optional[str] = None


class FeedVideoItem(BaseModel):
    id: int
    object_key: str
    mime_type: Optional[str] = None
    word: WordSummary
    sense: FeedSenseSummary


class FeedResponse(BaseModel):
    items: list[FeedVideoItem] = Field(default_factory=list)
    next_cursor: Optional[str] = None
    has_more: bool
