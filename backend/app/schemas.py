from typing import Optional

from pydantic import BaseModel, ConfigDict, Field


class ValueInput(BaseModel):
    value: str = Field(min_length=1, max_length=10_000)


class ItemResponse(BaseModel):
    key: str
    value: str


class SetItemResponse(ItemResponse):
    created: bool


class HealthResponse(BaseModel):
    status: str


class OrmResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)


class WordBookSummary(OrmResponse):
    id: int
    name: str
    description: Optional[str] = None


class WordSummary(OrmResponse):
    id: int
    text: str
    normalized_text: str
    language_code: str


class SenseObjectKeyResponse(OrmResponse):
    id: int
    object_key: str
    object_type: str
    mime_type: Optional[str] = None
    position: int


class SenseResponse(OrmResponse):
    id: int
    definition: str
    phonetic: str
    part_of_speech: Optional[str] = None
    example: Optional[str] = None
    position: int
    object_keys: list[SenseObjectKeyResponse] = Field(default_factory=list)


class WordBookEntryResponse(BaseModel):
    entry_id: int
    learning_definition: str
    position: int
    note: Optional[str] = None
    word: WordSummary
    senses: list[SenseResponse] = Field(default_factory=list)


class WordBookContentsResponse(BaseModel):
    word_book: WordBookSummary
    entries: list[WordBookEntryResponse] = Field(default_factory=list)


class WordSensesResponse(BaseModel):
    word: WordSummary
    senses: list[SenseResponse] = Field(default_factory=list)
