import logging

from sentence_transformers import CrossEncoder

logger = logging.getLogger(__name__)
MODEL_NAME = "cross-encoder/ms-marco-MiniLM-L-6-v2"


class Reranker:
    def __init__(self):
        logger.info("Loading reranker model: %s", MODEL_NAME)
        self.model = CrossEncoder(MODEL_NAME)
        logger.info("Reranker model loaded.")

    def score(self, query: str, passages: list[str]) -> list[float]:
        if not query or not query.strip():
            raise ValueError("query must not be empty")
        if not passages:
            raise ValueError("passages must not be empty")
        try:
            # Truncate to keep inference deterministic and within model limits
            pairs = [(query[:500], p[:1000]) for p in passages]
            scores = self.model.predict(pairs)
            return scores.tolist()
        except Exception as e:
            logger.error("Reranking failed (query='%s...' %d passages): %s",
                         query[:40], len(passages), e)
            raise RuntimeError(f"Reranking inference failed: {e}") from e
