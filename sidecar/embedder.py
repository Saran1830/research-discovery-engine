import logging

from sentence_transformers import SentenceTransformer

logger = logging.getLogger(__name__)
MODEL_NAME = "all-MiniLM-L6-v2"


class Embedder:
    def __init__(self):
        logger.info("Loading embedding model: %s", MODEL_NAME)
        self.model = SentenceTransformer(MODEL_NAME)
        logger.info("Embedding model loaded.")

    def embed(self, texts: list[str]) -> list[list[float]]:
        if not texts:
            raise ValueError("texts must not be empty")
        # Guard against extremely long inputs to prevent OOM
        safe = [t[:2000] if isinstance(t, str) else str(t)[:2000] for t in texts]
        try:
            vectors = self.model.encode(safe, normalize_embeddings=True)
            return vectors.tolist()
        except Exception as e:
            logger.error("Embedding failed for %d texts: %s", len(texts), e)
            raise RuntimeError(f"Embedding inference failed: {e}") from e
