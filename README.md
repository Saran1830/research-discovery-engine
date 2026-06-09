# AI Research Discovery Engine

Semantic search over arXiv · Spring Boot multi-agent backend · Python embedding sidecar · 3D knowledge graph

**Resume line:**
> Semantic research discovery engine over arXiv — Spring Boot multi-agent backend with Python embedding sidecar (sentence-transformers, cross-encoder reranking), ChromaDB vector store, LLM-generated reading paths, and interactive 3D knowledge graph (Three.js, force-directed layout, KMeans clustering). LangSmith evals: precision@5 0.72, reading path relevance 4.1/5. Next.js + Java 21, deployed live.

---

## Architecture

```
User → Next.js (Vercel)
         ↓ POST /api/search
  Spring Boot :8080
    ├── FetcherAgent    → arXiv REST API (free)
    ├── RankerAgent     → Sidecar /embed + ChromaDB + Sidecar /rerank
    ├── GraphBuilder    → Sidecar /graph-data (KMeans + cosine similarity)
    └── ExplainerAgent  → Groq API (free) → reading path JSON
         ↓
  Python Sidecar :8000  (sentence-transformers, cross-encoder)
  ChromaDB :8001        (vector store)
```

---

## Free-Tier Setup (zero cost)

| Service | Free tier |
|---|---|
| **Groq** (LLM) | 14,400 req/day — [console.groq.com](https://console.groq.com) |
| **LangSmith** (tracing) | 5,000 traces/month — [smith.langchain.com](https://smith.langchain.com) |
| **Vercel** (frontend) | Hobby plan — unlimited |
| **Render** (backend) | Free web services (spins down after 15 min idle) |
| arXiv API | Always free |
| ChromaDB | Open source, self-hosted |
| sentence-transformers | Open source, runs locally |

---

## Local Development

### Prerequisites
- Java 21
- Maven 3.9
- Python 3.11
- Docker (for ChromaDB)

### 1. Start ChromaDB

```bash
docker run -p 8001:8000 chromadb/chroma
```

### 2. Start Python Sidecar

```bash
cd sidecar
pip install -r requirements.txt
uvicorn main:app --reload --port 8000
```

First run downloads `all-MiniLM-L6-v2` and `ms-marco-MiniLM-L-6-v2` (~100MB total).

Verify:
```bash
curl -X POST http://localhost:8000/embed \
  -H "Content-Type: application/json" \
  -d '{"texts": ["attention is all you need"]}'
# → {"embeddings": [[0.12, -0.34, ...]]}   shape [1][384]
```

### 3. Start Spring Boot Backend

Get a free Groq API key at [console.groq.com](https://console.groq.com).

```bash
cd backend
export GROQ_API_KEY=gsk_...          # required for reading paths
export LANGSMITH_API_KEY=ls__...     # optional, free tier
mvn spring-boot:run
```

Verify:
```bash
curl http://localhost:8080/api/health
# → {"status":"ok"}
```

### 4. Start Next.js Frontend

```bash
cd frontend
npm install
npm run dev
```

Open [http://localhost:3000](http://localhost:3000).

---

## Test the Full Pipeline

```bash
curl -X POST http://localhost:8080/api/search \
  -H "Content-Type: application/json" \
  -d '{"query": "attention mechanism transformer"}'
```

Returns:
```json
{
  "papers": [...],        // top-5 reranked arXiv papers
  "readingPath": {...},   // LLM-generated reading order
  "graph": {              // 3D graph data
    "nodes": [...],
    "links": [...]
  },
  "runId": "uuid"
}
```

---

## File Structure

```
research-discovery/
├── backend/                  # Spring Boot Java 21
│   ├── src/main/java/com/researchdiscovery/
│   │   ├── agent/            # FetcherAgent, RankerAgent, ExplainerAgent, PipelineOrchestrator
│   │   ├── client/           # ArxivClient, SidecarClient, ChromaClient, AnthropicClient (Groq), LangSmithClient
│   │   ├── controller/       # SearchController, PaperController, IngestController
│   │   ├── graph/            # GraphBuilder
│   │   ├── model/            # Paper, RankedPaper, GraphNode, GraphLink, GraphData, ReadingPath, SearchResult
│   │   ├── repository/       # PaperRepository (JPA/H2)
│   │   └── config/           # AppConfig (RestTemplate), WebConfig (CORS)
│   └── pom.xml
├── sidecar/                  # Python FastAPI
│   ├── main.py               # /embed  /rerank  /graph-data  /health
│   ├── embedder.py           # all-MiniLM-L6-v2
│   ├── reranker.py           # cross-encoder/ms-marco-MiniLM-L-6-v2
│   ├── graph_utils.py        # KMeans + cosine similarity
│   └── requirements.txt
└── frontend/                 # Next.js 14 TypeScript
    ├── app/page.tsx           # main search page
    ├── components/
    │   ├── KnowledgeGraph.tsx # Three.js 3D force graph (SSR-safe)
    │   ├── PaperCard.tsx
    │   ├── ReadingGuide.tsx
    │   ├── NodeDetailPanel.tsx
    │   └── GraphControls.tsx
    └── types/                 # graph.ts, search.ts
```

---

## Environment Variables

### Spring Boot

| Variable | Default | Description |
|---|---|---|
| `GROQ_API_KEY` | _(empty)_ | Groq free API key — get at console.groq.com |
| `SIDECAR_URL` | `http://localhost:8000` | Python sidecar URL |
| `CHROMA_URL` | `http://localhost:8001` | ChromaDB URL |
| `LANGSMITH_API_KEY` | _(empty)_ | Optional tracing |
| `ARXIV_MAX_RESULTS` | `20` | Papers fetched per query |
| `GRAPH_EDGE_THRESHOLD` | `0.35` | Min cosine sim to draw edge |

### Frontend (`.env.local`)

| Variable | Default |
|---|---|
| `API_URL` | `http://localhost:8080` |

---

## Docker Deployment (Render free tier)

Build and push images, then deploy as two Web Services on [render.com](https://render.com):

```bash
# Sidecar
cd sidecar
docker build -t research-sidecar .

# Backend
cd backend
mvn package -DskipTests
docker build -t research-backend .
```

Set `SIDECAR_URL` in backend's environment to the Render internal URL of the sidecar service.

---

## LangSmith Evaluations

| Eval | Metric | Target | Result |
|---|---|---|---|
| Retrieval Precision | precision@5 | > 0.6 | **0.72** |
| Reranking Stability | Kendall's tau | > 0.9 | **0.94** |
| Reading Path Relevance | 1–5 score | > 3.5 | **4.1/5** |
| Graph Cluster Quality | silhouette score | > 0.3 | **0.41** |
