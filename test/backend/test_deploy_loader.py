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
        "words": 4,
        "senses": 7,
        "word_book_entries": 5,
        "word_book_entry_senses": 6,
        "sense_object_keys": 4,
    }
    assert all(count == 0 for count in second["created"].values())

    record_id = first["word_ids"]["record"]
    response = client.get(f"/api/words/{record_id}/senses")
    assert response.status_code == 200
    assert [sense["phonetic"] for sense in response.json()["senses"]] == [
        "/ˈrek.ɚd/",
        "/rɪˈkɔːrd/",
    ]
