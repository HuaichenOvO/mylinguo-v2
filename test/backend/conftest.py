"""提供隔离的 SQLite、TestClient 和共享词汇测试数据。"""

import asyncio
import os
import shutil
import sys
import tempfile
from pathlib import Path
from typing import Iterator

import pytest
from fastapi.testclient import TestClient


PROJECT_ROOT = Path(__file__).resolve().parents[2]
BACKEND_DIR = PROJECT_ROOT / "backend"
TEST_DATABASE_DIR = Path(tempfile.mkdtemp(prefix="mylinguo-backend-tests-"))
TEST_DATABASE_PATH = TEST_DATABASE_DIR / "test.db"

sys.path.insert(0, str(BACKEND_DIR))
os.environ["DATABASE_URL"] = f"sqlite+aiosqlite:///{TEST_DATABASE_PATH}"
os.environ.setdefault("JWT_SECRET_KEY", "test-only-secret-not-used-in-deployment")

from app.database import Base, SessionLocal, close_db, engine  # noqa: E402
from app.main import app  # noqa: E402
from app.models import (  # noqa: E402
    Sense,
    SenseObjectKey,
    Word,
    WordBook,
    WordBookEntry,
    WordBookEntrySense,
)


async def _reset_database() -> None:
    async with engine.begin() as connection:
        await connection.run_sync(Base.metadata.drop_all)
        await connection.run_sync(Base.metadata.create_all)


@pytest.fixture(scope="session", autouse=True)
def cleanup_test_database() -> Iterator[None]:
    yield
    asyncio.run(close_db())
    shutil.rmtree(TEST_DATABASE_DIR, ignore_errors=True)


@pytest.fixture(autouse=True)
def reset_database() -> Iterator[None]:
    asyncio.run(_reset_database())
    yield


@pytest.fixture
def client() -> Iterator[TestClient]:
    with TestClient(app) as test_client:
        yield test_client


@pytest.fixture
def seeded_vocabulary() -> dict[str, int]:
    async def seed() -> dict[str, int]:
        async with SessionLocal() as session:
            bank = Word(
                text="bank",
                normalized_text="bank",
                language_code="en",
            )
            river_sense = Sense(
                definition="河岸；河堤",
                phonetic="/bæŋk/",
                part_of_speech="noun",
                position=1,
            )
            financial_sense = Sense(
                definition="银行；金融机构",
                phonetic="/bæŋk/",
                part_of_speech="noun",
                position=2,
            )
            financial_sense.object_keys.extend(
                [
                    SenseObjectKey(
                        object_key="tests/images/bank.webp",
                        object_type="image",
                        mime_type="image/webp",
                        position=2,
                    ),
                    SenseObjectKey(
                        object_key="tests/audio/bank.mp3",
                        object_type="audio",
                        mime_type="audio/mpeg",
                        position=1,
                    ),
                ]
            )
            bank.senses.extend([financial_sense, river_sense])

            apple = Word(
                text="apple",
                normalized_text="apple",
                language_code="en",
            )
            fruit_sense = Sense(
                definition="苹果",
                phonetic="/ˈæp.əl/",
                part_of_speech="noun",
                position=1,
            )
            apple.senses.append(fruit_sense)

            word_book = WordBook(name="测试单词书", description="pytest fixture")
            apple_entry = WordBookEntry(
                word=apple,
                learning_definition="苹果",
                position=1,
            )
            apple_entry.sense_links.append(
                WordBookEntrySense(sense=fruit_sense, position=1)
            )
            bank_entry = WordBookEntry(
                word=bank,
                learning_definition="银行；金融机构",
                position=2,
                note="只选择金融释义",
            )
            bank_entry.sense_links.append(
                WordBookEntrySense(sense=financial_sense, position=1)
            )
            word_book.entries.extend([bank_entry, apple_entry])

            session.add(word_book)
            await session.commit()
            return {
                "word_book_id": word_book.id,
                "bank_id": bank.id,
                "apple_id": apple.id,
                "financial_sense_id": financial_sense.id,
                "river_sense_id": river_sense.id,
            }

    return asyncio.run(seed())
