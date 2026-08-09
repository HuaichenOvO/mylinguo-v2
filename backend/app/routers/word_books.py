from typing import Annotated

from fastapi import APIRouter, Depends, HTTPException, Path, status
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import joinedload, selectinload

from ..database import get_session
from ..models import Sense, WordBook, WordBookEntry, WordBookEntrySense
from ..schemas import (
    WordBookContentsResponse,
    WordBookEntryResponse,
    WordBookSummary,
)
from ._serialization import to_sense_response, to_word_summary


router = APIRouter(prefix="/api/word-books", tags=["word-books"])
WordBookId = Annotated[int, Path(gt=0, description="WordBook ID")]
SessionDependency = Annotated[AsyncSession, Depends(get_session)]


@router.get(
    "",
    response_model=list[WordBookSummary],
    summary="获取全部单词书",
)
async def list_word_books(
    session: SessionDependency,
) -> list[WordBookSummary]:
    statement = select(WordBook).order_by(WordBook.id)
    word_books = (await session.scalars(statement)).all()
    return [WordBookSummary.model_validate(word_book) for word_book in word_books]


@router.get(
    "/{word_book_id}/words",
    response_model=WordBookContentsResponse,
    summary="获取一本单词书里的全部单词",
    description=(
        "按书内顺序返回 WordBookEntry、书内合并学习释义、Word，"
        "以及该释义对应的 Sense 来源。"
    ),
    responses={404: {"description": "WordBook 不存在"}},
)
async def get_word_book_words(
    word_book_id: WordBookId,
    session: SessionDependency,
) -> WordBookContentsResponse:
    word_book = await session.get(WordBook, word_book_id)
    if word_book is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"WordBook {word_book_id} was not found",
        )

    statement = (
        select(WordBookEntry)
        .where(WordBookEntry.word_book_id == word_book_id)
        .options(
            joinedload(WordBookEntry.word),
            selectinload(WordBookEntry.sense_links)
            .selectinload(WordBookEntrySense.sense)
            .selectinload(Sense.object_keys),
        )
        .order_by(WordBookEntry.position, WordBookEntry.id)
    )
    entries = (await session.scalars(statement)).all()

    entry_responses = []
    for entry in entries:
        sense_links = sorted(
            entry.sense_links,
            key=lambda link: (link.position, link.sense_id),
        )
        entry_responses.append(
            WordBookEntryResponse(
                entry_id=entry.id,
                learning_definition=entry.learning_definition,
                position=entry.position,
                note=entry.note,
                word=to_word_summary(entry.word),
                senses=[to_sense_response(link.sense) for link in sense_links],
            )
        )

    return WordBookContentsResponse(
        word_book=WordBookSummary.model_validate(word_book),
        entries=entry_responses,
    )
