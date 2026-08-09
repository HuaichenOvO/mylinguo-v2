"""验证单词完整释义的响应、排序和错误处理。"""

from fastapi.testclient import TestClient

from app.schemas import WordSensesResponse


def test_word_senses_returns_all_senses_in_order(
    client: TestClient,
    seeded_vocabulary: dict[str, int],
) -> None:
    response = client.get(f"/api/words/{seeded_vocabulary['bank_id']}/senses")

    assert response.status_code == 200
    result = WordSensesResponse.model_validate(response.json())
    assert result.word.text == "bank"
    assert [sense.id for sense in result.senses] == [
        seeded_vocabulary["river_sense_id"],
        seeded_vocabulary["financial_sense_id"],
    ]
    assert all(sense.phonetic == "/bæŋk/" for sense in result.senses)


def test_word_senses_returns_404_and_validates_id(client: TestClient) -> None:
    assert client.get("/api/words/999/senses").status_code == 404
    assert client.get("/api/words/-1/senses").status_code == 422
