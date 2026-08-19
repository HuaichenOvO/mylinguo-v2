"""验证短视频 Feed 的 Sense 映射、游标分页和参数边界。"""

import asyncio

from fastapi.testclient import TestClient

from app.database import SessionLocal
from app.models import Sense, SenseObjectKey, Word
from app.schemas import FeedResponse


def _seed_videos(count: int = 3) -> list[int]:
    async def seed() -> list[int]:
        async with SessionLocal() as session:
            videos = []
            for index in range(count):
                word = Word(
                    text=f"video-{index}",
                    normalized_text=f"video-{index}",
                    language_code="en",
                )
                sense = Sense(
                    definition=f"视频释义 {index}",
                    phonetic=f"/video-{index}/",
                    position=1,
                )
                video = SenseObjectKey(
                    object_key=f"clips/video-{index}.mp4",
                    object_type="video",
                    mime_type="video/mp4",
                    position=1,
                )
                sense.object_keys.append(video)
                word.senses.append(sense)
                session.add(word)
                videos.append(video)

            await session.commit()
            return [video.id for video in videos]

    return asyncio.run(seed())


def test_feed_returns_video_and_its_word_and_sense(client: TestClient) -> None:
    video_ids = _seed_videos(1)

    response = client.get("/api/feed")

    assert response.status_code == 200
    result = FeedResponse.model_validate(response.json())
    assert [item.id for item in result.items] == video_ids
    assert result.items[0].word.text == "video-0"
    assert result.items[0].sense.definition == "视频释义 0"
    assert result.items[0].object_key == "clips/video-0.mp4"
    assert "video_url" not in response.json()["items"][0]
    assert result.next_cursor is None
    assert result.has_more is False


def test_feed_uses_opaque_keyset_cursor(client: TestClient) -> None:
    video_ids = _seed_videos(3)

    first = FeedResponse.model_validate(client.get("/api/feed?limit=2").json())
    second_response = client.get(
        "/api/feed",
        params={"limit": 2, "cursor": first.next_cursor},
    )
    second = FeedResponse.model_validate(second_response.json())

    assert [item.id for item in first.items] == video_ids[:2]
    assert first.next_cursor is not None
    assert first.has_more is True
    assert second_response.status_code == 200
    assert [item.id for item in second.items] == video_ids[2:]
    assert second.next_cursor is None
    assert second.has_more is False


def test_feed_ignores_non_video_objects_and_validates_inputs(
    client: TestClient,
    seeded_vocabulary: dict[str, int],
) -> None:
    assert seeded_vocabulary["financial_sense_id"] > 0
    assert client.get("/api/feed").json()["items"] == []
    assert client.get("/api/feed?limit=0").status_code == 422
    assert client.get("/api/feed?limit=21").status_code == 422
    assert client.get("/api/feed?cursor=not-a-cursor").status_code == 400
