import logging

import numpy as np
from sklearn.cluster import KMeans

from models import GraphResponse

logger = logging.getLogger(__name__)


class GraphUtils:
    def compute(self, embeddings: list[list[float]], n_clusters: int) -> GraphResponse:
        if not embeddings:
            raise ValueError("embeddings must not be empty")

        try:
            E = np.array(embeddings, dtype=np.float32)
        except (ValueError, TypeError) as e:
            raise ValueError(f"embeddings must be a 2-D list of floats: {e}") from e

        if E.ndim != 2:
            raise ValueError(f"embeddings must be 2-D, got shape {E.shape}")

        n = len(embeddings)
        # Embeddings are L2-normalised by the embedder, so dot product == cosine similarity
        sim: list[list[float]] = (E @ E.T).tolist()

        k = min(n_clusters, n)
        logger.info("KMeans: n_samples=%d, k=%d", n, k)
        try:
            labels = KMeans(n_clusters=k, n_init="auto", random_state=42).fit_predict(E)
            clusters: list[int] = labels.tolist()
        except Exception as e:
            logger.warning("KMeans failed (%s) — using round-robin cluster labels", e)
            clusters = [i % k for i in range(n)]

        return GraphResponse(clusters=clusters, similarity_matrix=sim)
