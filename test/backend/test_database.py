"""验证 SQLAlchemy 数据持久化、唯一约束和外键级联。"""

import asyncio

from sqlalchemy import delete, select
from sqlalchemy.exc import IntegrityError

from app.database import SessionLocal
from app.models import Sense, SenseObjectKey, Word, WordBook, WordBookEntry


def test_database_round_trip_and_foreign_key_cascade() -> None:
    async def scenario() -> None:
        async with SessionLocal() as session:
            word = Word(
                text="record",
                normalized_text="record",
                language_code="en",
            )
            sense = Sense(
                definition="记录",
                phonetic="/rɪˈkɔːrd/",
                part_of_speech="verb",
                position=1,
            )
            object_key = SenseObjectKey(
                object_key="tests/audio/record.mp3",
                object_type="audio",
                position=1,
            )
            sense.object_keys.append(object_key)
            word.senses.append(sense)
            session.add(word)
            await session.commit()
            word_id, sense_id, object_key_id = word.id, sense.id, object_key.id

        async with SessionLocal() as session:
            loaded = await session.scalar(select(Word).where(Word.id == word_id))
            assert loaded is not None and loaded.text == "record"
            await session.execute(delete(Word).where(Word.id == word_id))
            await session.commit()

        async with SessionLocal() as session:
            assert await session.get(Word, word_id) is None
            assert await session.get(Sense, sense_id) is None
            assert await session.get(SenseObjectKey, object_key_id) is None

    asyncio.run(scenario())


def test_word_natural_key_is_unique() -> None:
    async def scenario() -> None:
        async with SessionLocal() as session:
            session.add_all(
                [
                    Word(text="Apple", normalized_text="apple", language_code="en"),
                    Word(text="apple", normalized_text="apple", language_code="en"),
                ]
            )
            try:
                await session.commit()
            except IntegrityError:
                await session.rollback()
                return
            raise AssertionError("duplicate Word natural key was accepted")

    asyncio.run(scenario())


def test_word_book_entry_requires_learning_definition() -> None:
    async def scenario() -> None:
        async with SessionLocal() as session:
            word = Word(
                text="apple",
                normalized_text="apple",
                language_code="en",
            )
            word_book = WordBook(name="缺少学习释义的测试书")
            word_book.entries.append(WordBookEntry(word=word, position=1))
            session.add(word_book)
            try:
                await session.commit()
            except IntegrityError:
                await session.rollback()
                return
            raise AssertionError("WordBookEntry without learning_definition was accepted")

    asyncio.run(scenario())
