from contextlib import asynccontextmanager
from typing import Annotated

from fastapi import Depends, FastAPI, HTTPException, Path, status
from sqlalchemy.ext.asyncio import AsyncSession

from .database import close_db, get_session, init_db
from .models import KeyValue
from .routers import word_books, words
from .schemas import HealthResponse, ItemResponse, SetItemResponse, ValueInput

# 依赖注入和参数校验，为了修饰下面接口接收的参数
SessionDependency = Annotated[AsyncSession, Depends(get_session)]
KeyPath = Annotated[str, Path(min_length=1, max_length=255)]


@asynccontextmanager
async def lifespan(_: FastAPI):
    await init_db()
    yield
    await close_db()


app = FastAPI(
    title="MyLinguo Backend",
    description="FastAPI + SQLAlchemy vocabulary API",
    version="0.1.0",
    lifespan=lifespan,
)

app.include_router(word_books.router)
app.include_router(words.router)


@app.get("/", tags=["meta"])
async def root() -> dict[str, str]:
    return {
        "message": "MyLinguo backend is running",
        "docs": "/docs",
        "health": "/health",
    }


@app.get("/health", response_model=HealthResponse, tags=["meta"])
async def health() -> HealthResponse:
    return HealthResponse(status="ok")


@app.get(
    "/api/items/{key}",
    response_model=ItemResponse,
    tags=["key-value"],
)
async def get_item(key: KeyPath, session: SessionDependency) -> ItemResponse:
    item = await session.get(KeyValue, key)
    if item is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Key '{key}' was not found",
        )
    return ItemResponse(key=item.key, value=item.value)


@app.put(
    "/api/items/{key}",
    response_model=SetItemResponse,
    tags=["key-value"],
)
async def set_item(
    key: KeyPath,
    payload: ValueInput,
    session: SessionDependency,
) -> SetItemResponse:
    item = await session.get(KeyValue, key)
    created = item is None

    if item is None:
        item = KeyValue(key=key, value=payload.value)
        session.add(item)
    else:
        item.value = payload.value

    await session.commit()
    return SetItemResponse(key=item.key, value=item.value, created=created)
