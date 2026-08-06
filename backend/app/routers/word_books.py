from typing import Annotated

from fastapi import APIRouter, HTTPException, Path, status

from ..schemas import WordBookContentsResponse, WordBookSummary


router = APIRouter(prefix="/api/word-books", tags=["word-books"])
WordBookId = Annotated[int, Path(gt=0, description="WordBook ID")]


@router.get(
    "",
    response_model=list[WordBookSummary],
    summary="获取全部单词书",
    responses={501: {"description": ""}},
)
async def list_word_books() -> list[WordBookSummary]:
    raise HTTPException(
        status_code=status.HTTP_501_NOT_IMPLEMENTED,
        detail="",
    )


@router.get(
    "/{word_book_id}/words",
    response_model=WordBookContentsResponse,
    summary="获取一本单词书里的全部单词",
    description="按书内顺序返回 WordBookEntry、Word 以及该书明确选择的 Sense。",
    responses={501: {"description": ""}},
)
async def get_word_book_words(
    word_book_id: WordBookId,
) -> WordBookContentsResponse:
    raise HTTPException(
        status_code=status.HTTP_501_NOT_IMPLEMENTED,
        detail=f"Word book {word_book_id} contents are ",
    )

