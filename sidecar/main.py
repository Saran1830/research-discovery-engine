import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from embedder import Embedder
from graph_utils import GraphUtils
from models import (EmbedRequest, EmbedResponse, GraphRequest, GraphResponse,
                    RerankRequest, RerankResponse)
from reranker import Reranker

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)
logger = logging.getLogger(__name__)

embedder: Embedder
reranker: Reranker
graph_utils: GraphUtils


@asynccontextmanager
async def lifespan(app: FastAPI):
    global embedder, reranker, graph_utils
    logger.info("Loading models...")
    embedder    = Embedder()
    reranker    = Reranker()
    graph_utils = GraphUtils()
    logger.info("All models loaded — sidecar ready.")
    yield
    logger.info("Sidecar shutting down.")


app = FastAPI(
    title="Research Discovery Embedding Sidecar",
    description="Embedding, reranking, and graph-data for the research discovery pipeline",
    version="1.0.0",
    lifespan=lifespan,
)


@app.exception_handler(Exception)
async def generic_exception_handler(request: Request, exc: Exception):
    logger.error("Unhandled exception on %s: %s", request.url.path, exc, exc_info=True)
    return JSONResponse(status_code=500, content={"detail": "Internal server error"})


@app.post("/embed", response_model=EmbedResponse)
def embed(req: EmbedRequest):
    logger.info("/embed — %d texts", len(req.texts))
    result = embedder.embed(req.texts)
    logger.debug("/embed — returning %d vectors dim=%d", len(result), len(result[0]) if result else 0)
    return EmbedResponse(embeddings=result)


@app.post("/rerank", response_model=RerankResponse)
def rerank(req: RerankRequest):
    logger.info("/rerank — %d passages", len(req.passages))
    return RerankResponse(scores=reranker.score(req.query, req.passages))


@app.post("/graph-data", response_model=GraphResponse)
def graph_data(req: GraphRequest):
    logger.info("/graph-data — %d embeddings k=%d", len(req.embeddings), req.n_clusters)
    return graph_utils.compute(req.embeddings, req.n_clusters)


@app.get("/health")
def health():
    return {
        "status": "ok",
        "models": {
            "embedder": "all-MiniLM-L6-v2",
            "reranker": "cross-encoder/ms-marco-MiniLM-L-6-v2",
        },
    }
