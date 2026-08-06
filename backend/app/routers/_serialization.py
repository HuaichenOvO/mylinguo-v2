from ..models import Sense, Word
from ..schemas import (
    SenseObjectKeyResponse,
    SenseResponse,
    WordSummary,
)


def to_word_summary(word: Word) -> WordSummary:
    return WordSummary.model_validate(word)


def to_sense_response(sense: Sense) -> SenseResponse:
    object_keys = sorted(
        sense.object_keys,
        key=lambda item: (item.position, item.id),
    )
    return SenseResponse(
        id=sense.id,
        definition=sense.definition,
        phonetic=sense.phonetic,
        part_of_speech=sense.part_of_speech,
        example=sense.example,
        position=sense.position,
        object_keys=[
            SenseObjectKeyResponse.model_validate(object_key)
            for object_key in object_keys
        ],
    )
