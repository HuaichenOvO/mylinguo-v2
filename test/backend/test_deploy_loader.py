"""验证部署样板加载器的幂等性及数据可查询性。"""

import asyncio

from fastapi.testclient import TestClient

from deploy.load_sample_data import load_sample_data


def test_deployment_sample_loader_is_idempotent_and_queryable(
    client: TestClient,
) -> None:
    first = asyncio.run(load_sample_data())
    second = asyncio.run(load_sample_data())

    assert first["created"] == {
        "word_books": 2,
        "words": 50,
        "senses": 60,
        "word_book_entries": 100,
        "word_book_entry_senses": 116,
        "sense_object_keys": 64,
    }
    assert all(count == 0 for count in second["created"].values())

    record_id = first["word_ids"]["record"]
    response = client.get(f"/api/words/{record_id}/senses")
    assert response.status_code == 200
    assert [sense["phonetic"] for sense in response.json()["senses"]] == [
        "/ˈrek.ɚd/",
        "/rɪˈkɔːrd/",
    ]

    book_response = client.get(
        f"/api/word-books/{first['word_book_ids']['基础英语']}/words"
    )
    assert book_response.status_code == 200
    record_entry = next(
        entry
        for entry in book_response.json()["entries"]
        if entry["word"]["text"] == "record"
    )
    assert record_entry["learning_definition"] == "记录；唱片；录制"

    basic_response = client.get(
        f"/api/word-books/{first['word_book_ids']['基础英语']}/words"
    )
    shuffled_response = client.get(
        f"/api/word-books/{first['word_book_ids']['基础英语（乱序）']}/words"
    )
    assert basic_response.status_code == 200
    assert shuffled_response.status_code == 200
    basic_words = [entry["word"]["text"] for entry in basic_response.json()["entries"]]
    shuffled_words = [
        entry["word"]["text"] for entry in shuffled_response.json()["entries"]
    ]
    assert len(basic_words) == len(shuffled_words) == 50
    assert set(basic_words) == set(shuffled_words)
    assert basic_words == sorted(basic_words)
    assert basic_words != shuffled_words

    feed_items = []
    cursor = None
    while True:
        params = {"limit": 20}
        if cursor is not None:
            params["cursor"] = cursor
        feed_response = client.get("/api/feed", params=params)
        assert feed_response.status_code == 200
        feed_page = feed_response.json()
        feed_items.extend(feed_page["items"])
        if not feed_page["has_more"]:
            break
        cursor = feed_page["next_cursor"]

    assert len(feed_items) == 60
    assert len({item["sense"]["id"] for item in feed_items}) == 60
    assert all(item["object_key"].endswith(".mp4") for item in feed_items)
    assert all(item["mime_type"] == "video/mp4" for item in feed_items)
