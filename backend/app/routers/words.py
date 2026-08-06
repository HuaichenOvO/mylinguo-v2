from typing import Annotated

from fastapi import APIRouter, Depends, HTTPException, Path, status
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import selectinload

from ..database import get_session
from ..models import Sense, Word
from ..schemas import WordSensesResponse
from ._serialization import to_sense_response, to_word_summary


router = APIRouter(prefix="/api/words", tags=["words"])
WordId = Annotated[int, Path(gt=0, description="Word ID")]
SessionDependency = Annotated[AsyncSession, Depends(get_session)]


@router.get(
    "/{word_id}/senses",
    response_model=WordSensesResponse,
    summary="获取一个单词的全部释义",
    description="返回 Word 及其全部 Sense；不限定某一本 WordBook。",
    responses={404: {"description": "Word 不存在"}},
)
async def get_word_senses(
    word_id: WordId,
    session: SessionDependency,
) -> WordSensesResponse:
    statement = (
        select(Word)
        .where(Word.id == word_id)
        .options(selectinload(Word.senses).selectinload(Sense.object_keys))
    )
    word = await session.scalar(statement)
    if word is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Word {word_id} was not found",
        )

    senses = sorted(word.senses, key=lambda sense: (sense.position, sense.id))
    return WordSensesResponse(
        word=to_word_summary(word),
        senses=[to_sense_response(sense) for sense in senses],
    )
