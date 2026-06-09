from pydantic import BaseModel, Field


class EmbedRequest(BaseModel):
    texts: list[str] = Field(..., min_length=1, max_length=100,
                             description="Texts to embed (1–100 items)")


class EmbedResponse(BaseModel):
    embeddings: list[list[float]]


class RerankRequest(BaseModel):
    query: str = Field(..., min_length=1, max_length=1000)
    passages: list[str] = Field(..., min_length=1, max_length=100)


class RerankResponse(BaseModel):
    scores: list[float]


class GraphRequest(BaseModel):
    embeddings: list[list[float]] = Field(..., min_length=1, max_length=100)
    n_clusters: int = Field(default=4, ge=2, le=10)


class GraphResponse(BaseModel):
    clusters: list[int]
    similarity_matrix: list[list[float]]
