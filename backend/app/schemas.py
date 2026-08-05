from pydantic import BaseModel, Field


class ValueInput(BaseModel):
    value: str = Field(min_length=1, max_length=10_000)


class ItemResponse(BaseModel):
    key: str
    value: str


class SetItemResponse(ItemResponse):
    created: bool


class HealthResponse(BaseModel):
    status: str

