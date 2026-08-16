import asyncio
import json
import sys
from pathlib import Path
from typing import Any

from sqlalchemy import select


BACKEND_DIR = Path(__file__).resolve().parent.parent
SAMPLE_DATA_PATH = Path(__file__).with_name("sample_data.json")
sys.path.insert(0, str(BACKEND_DIR))

from app.database import SessionLocal, close_db, init_db  # noqa: E402
from app.models import (  # noqa: E402
    Sense,
    SenseObjectKey,
    Word,
    WordBook,
    WordBookEntry,
    WordBookEntrySense,
)


def read_sample_data() -> dict[str, Any]:
    with SAMPLE_DATA_PATH.open(encoding="utf-8") as sample_file:
        return json.load(sample_file)


async def load_sample_data() -> dict[str, Any]:
    data = read_sample_data()
    created = {
        "word_books": 0,
        "words": 0,
        "senses": 0,
        "word_book_entries": 0,
        "word_book_entry_senses": 0,
        "sense_object_keys": 0,
    }
    word_refs: dict[str, Word] = {}
    sense_refs: dict[str, Sense] = {}
    word_book_refs: dict[str, WordBook] = {}
    expanded_word_book_entries: list[dict[str, Any]] | None = None

    await init_db()
    async with SessionLocal() as session:
        for word_data in data["words"]:
            word = await session.scalar(
                select(Word).where(
                    Word.language_code == word_data["language_code"],
                    Word.normalized_text == word_data["normalized_text"],
                )
            )
            if word is None:
                word = Word(
                    text=word_data["text"],
                    normalized_text=word_data["normalized_text"],
                    language_code=word_data["language_code"],
                )
                session.add(word)
                await session.flush()
                created["words"] += 1
            else:
                word.text = word_data["text"]
            word_refs[word_data["ref"]] = word

            for sense_data in word_data["senses"]:
                sense = await session.scalar(
                    select(Sense).where(
                        Sense.word_id == word.id,
                        Sense.definition == sense_data["definition"],
                    )
                )
                if sense is None:
                    sense = Sense(
                        word_id=word.id,
                        definition=sense_data["definition"],
                        phonetic=sense_data["phonetic"],
                        part_of_speech=sense_data.get("part_of_speech"),
                        example=sense_data.get("example"),
                        position=sense_data["position"],
                    )
                    session.add(sense)
                    await session.flush()
                    created["senses"] += 1
                else:
                    sense.phonetic = sense_data["phonetic"]
                    sense.part_of_speech = sense_data.get("part_of_speech")
                    sense.example = sense_data.get("example")
                    sense.position = sense_data["position"]
                sense_refs[sense_data["ref"]] = sense

                for object_data in sense_data.get("objects", []):
                    object_key = await session.scalar(
                        select(SenseObjectKey).where(
                            SenseObjectKey.object_key == object_data["object_key"]
                        )
                    )
                    if object_key is None:
                        object_key = SenseObjectKey(
                            sense_id=sense.id,
                            object_key=object_data["object_key"],
                            object_type=object_data["object_type"],
                            mime_type=object_data.get("mime_type"),
                            position=object_data["position"],
                        )
                        session.add(object_key)
                        created["sense_object_keys"] += 1
                    elif object_key.sense_id != sense.id:
                        raise ValueError(
                            f"Object key {object_key.object_key!r} belongs to another Sense"
                        )
                    else:
                        object_key.object_type = object_data["object_type"]
                        object_key.mime_type = object_data.get("mime_type")
                        object_key.position = object_data["position"]

        for book_data in data["word_books"]:
            word_book = await session.scalar(
                select(WordBook).where(WordBook.name == book_data["name"])
            )
            if word_book is None:
                word_book = WordBook(
                    name=book_data["name"],
                    description=book_data.get("description"),
                )
                session.add(word_book)
                await session.flush()
                created["word_books"] += 1
            else:
                word_book.description = book_data.get("description")
            word_book_refs[book_data["name"]] = word_book

            entry_data_list = list(book_data["entries"])
            if book_data.get("all_words"):
                explicit_entries = {
                    entry["word_ref"]: entry for entry in entry_data_list
                }
                for word_data in data["words"]:
                    if word_data["ref"] not in explicit_entries:
                        explicit_entries[word_data["ref"]] = {
                            "word_ref": word_data["ref"],
                            "learning_definition": "；".join(
                                sense["definition"] for sense in word_data["senses"]
                            ),
                            "sense_refs": [
                                sense["ref"] for sense in word_data["senses"]
                            ],
                            "position": len(explicit_entries) + 1,
                            "note": None,
                        }
                entry_data_list = list(explicit_entries.values())

            if book_data.get("order") == "shuffled" and expanded_word_book_entries:
                entry_data_list = [dict(entry) for entry in expanded_word_book_entries]
            elif book_data.get("all_words") and expanded_word_book_entries is None:
                expanded_word_book_entries = [
                    dict(entry) for entry in entry_data_list
                ]

            if book_data.get("order") == "alphabetical":
                entry_data_list.sort(
                    key=lambda entry: word_refs[entry["word_ref"]].normalized_text
                )
                expanded_word_book_entries = [
                    dict(entry) for entry in entry_data_list
                ]

            if book_data.get("order") == "shuffled":
                # 固定置换保证每次部署顺序一致，同时不依赖随机数种子。
                entry_data_list = [
                    entry_data_list[index]
                    for index in sorted(
                        range(len(entry_data_list)),
                        key=lambda index: (index * 37) % len(entry_data_list),
                    )
                ]

            for position, entry_data in enumerate(entry_data_list, start=1):
                entry_data = {**entry_data, "position": position}
                word = word_refs[entry_data["word_ref"]]
                entry = await session.scalar(
                    select(WordBookEntry).where(
                        WordBookEntry.word_book_id == word_book.id,
                        WordBookEntry.word_id == word.id,
                    )
                )
                if entry is None:
                    entry = WordBookEntry(
                        word_book_id=word_book.id,
                        word_id=word.id,
                        learning_definition=entry_data["learning_definition"],
                        position=entry_data["position"],
                        note=entry_data.get("note"),
                    )
                    session.add(entry)
                    await session.flush()
                    created["word_book_entries"] += 1
                else:
                    entry.learning_definition = entry_data["learning_definition"]
                    entry.position = entry_data["position"]
                    entry.note = entry_data.get("note")

                for link_position, sense_ref in enumerate(
                    entry_data["sense_refs"], start=1
                ):
                    sense = sense_refs[sense_ref]
                    if sense.word_id != word.id:
                        raise ValueError(
                            f"Sense {sense_ref!r} does not belong to Word {word.text!r}"
                        )
                    link = await session.get(
                        WordBookEntrySense,
                        (entry.id, sense.id),
                    )
                    if link is None:
                        session.add(
                            WordBookEntrySense(
                                entry_id=entry.id,
                                sense_id=sense.id,
                                position=link_position,
                            )
                        )
                        created["word_book_entry_senses"] += 1
                    else:
                        link.position = link_position

        await session.commit()

    return {
        "status": "ok",
        "source": str(SAMPLE_DATA_PATH),
        "created": created,
        "word_book_ids": {
            name: word_book.id
            for name, word_book in word_book_refs.items()
        },
        "word_ids": {ref: word.id for ref, word in word_refs.items()},
    }


async def main() -> None:
    try:
        result = await load_sample_data()
        print(json.dumps(result, ensure_ascii=False, indent=2))
    finally:
        await close_db()


if __name__ == "__main__":
    asyncio.run(main())
