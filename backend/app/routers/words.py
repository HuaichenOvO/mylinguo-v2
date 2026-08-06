from typing import Annotated

from fastapi import APIRouter, HTTPException, Path, status

from ..schemas import WordSensesResponse


router = APIRouter(prefix="/api/words", tags=["words"])
WordId = Annotated[int, Path(gt=0, description="Word ID")]


@router.get(
    "/{word_id}/senses",
    response_model=WordSensesResponse,
    summary="获取一个单词的全部释义",
    description="返回 Word 及其全部 Sense；不限定某一本 WordBook。",
    responses={501: {"description": "接口尚未实现"}},
)
async def get_word_senses(word_id: WordId) -> WordSensesResponse:
    raise HTTPException(
        status_code=status.HTTP_501_NOT_IMPLEMENTED,
        detail=f"Word {word_id} senses are not implemented yet",
    )

