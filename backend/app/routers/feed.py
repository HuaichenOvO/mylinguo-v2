"""Short-video feed endpoints."""

import base64
import binascii
from typing import Annotated, Optional

from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import joinedload

from ..database import get_session
from ..models import Sense, SenseObjectKey
from ..schemas import FeedResponse, FeedSenseSummary, FeedVideoItem, WordSummary


router = APIRouter(prefix="/api/feed", tags=["feed"])
SessionDependency = Annotated[AsyncSession, Depends(get_session)]
PageLimit = Annotated[
    int,
    Query(ge=1, le=20, description="Number of videos to return (1-20)"),
]
Cursor = Annotated[
    Optional[str],
    Query(description="Opaque cursor returned by the previous page"),
]


def _encode_cursor(object_id: int) -> str:
    raw = f"v1:{object_id}".encode("ascii")
    return base64.urlsafe_b64encode(raw).decode("ascii").rstrip("=")


def _decode_cursor(cursor: Optional[str]) -> Optional[int]:
    if cursor is None:
        return None

    try:
        padded = cursor + "=" * (-len(cursor) % 4)
        version, object_id = base64.b64decode(
            padded,
            altchars=b"-_",
            validate=True,
        ).decode("ascii").split(":", maxsplit=1)
        value = int(object_id)
    except (binascii.Error, UnicodeDecodeError, ValueError):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Invalid feed cursor",
        ) from None

    if version != "v1" or value <= 0 or str(value) != object_id:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Invalid feed cursor",
        )
    return value


@router.get(
    "",
    response_model=FeedResponse,
    summary="获取短视频 Feed",
    description=(
        "按稳定游标分页返回关联到 Sense 的短视频及其 Word/Sense 文案。"
        "客户端使用 object_key 和自身配置的服务端基址加载视频文件。"
    ),
    responses={400: {"description": "cursor 无效"}},
)
async def get_feed(
    session: SessionDependency,
    limit: PageLimit = 10,
    cursor: Cursor = None,
) -> FeedResponse:
    after_id = _decode_cursor(cursor)
    statement = (
        select(SenseObjectKey)
        .where(SenseObjectKey.object_type == "video")
        .options(joinedload(SenseObjectKey.sense).joinedload(Sense.word))
        .order_by(SenseObjectKey.id)
        .limit(limit + 1)
    )
    if after_id is not None:
        statement = statement.where(SenseObjectKey.id > after_id)

    videos = list((await session.scalars(statement)).all())
    has_more = len(videos) > limit
    page = videos[:limit]

    items = [
        FeedVideoItem(
            id=video.id,
            object_key=video.object_key,
            mime_type=video.mime_type,
            word=WordSummary.model_validate(video.sense.word),
            sense=FeedSenseSummary.model_validate(video.sense),
        )
        for video in page
    ]
    return FeedResponse(
        items=items,
        next_cursor=_encode_cursor(page[-1].id) if has_more else None,
        has_more=has_more,
    )
