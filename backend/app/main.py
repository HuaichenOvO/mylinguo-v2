from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import FastAPI
from fastapi.staticfiles import StaticFiles

from .database import close_db, init_db
from .error_handlers import register_error_handlers
from .routers import auth, feed, users, word_books, words
from .schemas import HealthResponse
from .tokens import ensure_secret_key_configured


@asynccontextmanager
async def lifespan(_: FastAPI):
    ensure_secret_key_configured()
    await init_db()
    yield
    await close_db()


app = FastAPI(
    title="MyLinguo Backend",
    description="FastAPI + SQLAlchemy vocabulary API",
    version="0.1.0",
    lifespan=lifespan,
)

register_error_handlers(app)

app.include_router(auth.router)
app.include_router(users.router)
app.include_router(word_books.router)
app.include_router(words.router)
app.include_router(feed.router)

# 本地开发阶段由后端直接提供仓库根目录下的媒体文件。对象键保存为相对
# blobs/ 的路径，未来迁移到对象存储/CDN 时 Feed API 只需替换 URL 生成方式。
app.mount(
    "/blobs",
    StaticFiles(
        directory=Path(__file__).resolve().parents[2] / "blobs",
        check_dir=False,
    ),
    name="blobs",
)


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
