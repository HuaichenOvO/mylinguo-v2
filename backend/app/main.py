from contextlib import asynccontextmanager
from fastapi import FastAPI

from .database import close_db, init_db
from .routers import word_books, words
from .schemas import HealthResponse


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
