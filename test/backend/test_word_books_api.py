"""验证单词书列表及书内选中释义的响应。"""

from fastapi.testclient import TestClient
from pydantic import TypeAdapter

from app.schemas import WordBookContentsResponse, WordBookSummary


def test_list_word_books_matches_response_schema(
    client: TestClient,
    seeded_vocabulary: dict[str, int],
) -> None:
    response = client.get("/api/word-books")

    assert response.status_code == 200
    books = TypeAdapter(list[WordBookSummary]).validate_python(response.json())
    assert [(book.id, book.name) for book in books] == [
        (seeded_vocabulary["word_book_id"], "测试单词书")
    ]


def test_word_book_contents_are_ordered_and_only_include_selected_senses(
    client: TestClient,
    seeded_vocabulary: dict[str, int],
) -> None:
    response = client.get(
        f"/api/word-books/{seeded_vocabulary['word_book_id']}/words"
    )

    assert response.status_code == 200
    contents = WordBookContentsResponse.model_validate(response.json())
    assert [entry.word.text for entry in contents.entries] == ["apple", "bank"]

    bank_entry = contents.entries[1]
    assert bank_entry.learning_definition == "银行；金融机构"
    assert bank_entry.note == "只选择金融释义"
    assert [sense.id for sense in bank_entry.senses] == [
        seeded_vocabulary["financial_sense_id"]
    ]
    assert bank_entry.senses[0].phonetic == "/bæŋk/"
    assert [item.object_type for item in bank_entry.senses[0].object_keys] == [
        "audio",
        "image",
    ]


def test_word_book_contents_returns_404_and_validates_id(client: TestClient) -> None:
    assert client.get("/api/word-books/999/words").status_code == 404
    assert client.get("/api/word-books/0/words").status_code == 422
