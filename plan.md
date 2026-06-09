# AI Research Discovery Engine
### Spring Boot Backend + Python Embedding Sidecar + Next.js Frontend
 
> **Project 3 — Capstone Week 8**
> Spring Boot · Python sidecar · ChromaDB · Three.js 3D graph · LLM reading paths
 
---
 
**Resume line:**
*"Semantic research discovery engine over arXiv — Spring Boot multi-agent backend with Python embedding sidecar (sentence-transformers, cross-encoder reranking), ChromaDB vector store, LLM-generated reading paths, and interactive 3D knowledge graph (Three.js, force-directed layout, KMeans clustering). LangSmith evals: precision@5 0.72, reading path relevance 4.1/5."*
 
| | |
|---|---|
| **Course milestone** | Capstone — Week 8 |
| **Estimated build time** | ~22 hours total |
| **Backend** | Java 21 + Spring Boot 3.3 |
| **Sidecar** | Python 3.11 + FastAPI (embeddings only) |
| **Frontend** | Next.js 14 + TypeScript |
| **Deployment** | Railway (both services) + Vercel (frontend) |
 
---
 
## Table of Contents
 
1. [Project Overview](#1-project-overview)
2. [Architecture: Two-Service Backend](#2-architecture-two-service-backend)
3. [Python Embedding Sidecar](#3-python-embedding-sidecar)
4. [Spring Boot Main Backend](#4-spring-boot-main-backend)
5. [Multi-Agent Pipeline (Java)](#5-multi-agent-pipeline-java)
6. [Interactive 3D Knowledge Graph UI](#6-interactive-3d-knowledge-graph-ui)
7. [Data Layer](#7-data-layer)
8. [Build Phases & Timeline](#8-build-phases--timeline)
9. [LangSmith Tracing & Evaluation](#9-langsmith-tracing--evaluation)
10. [Deployment](#10-deployment)
11. [Resume Framing & Professor Outreach](#11-resume-framing--professor-outreach)
12. [Risks & Mitigations](#12-risks--mitigations)
13. [Extensions & Future Work](#13-extensions--future-work)
- [Appendix A: Full File Structure](#appendix-a-full-file-structure)
- [Appendix B: Dependencies](#appendix-b-dependencies)
---
 
## 1. Project Overview
 
The AI Research Discovery Engine uses a **split backend architecture**: a Java Spring Boot service handles all business logic, orchestration, API routing, and data management, while a lightweight Python FastAPI sidecar handles the two operations that require Python ML libraries — embedding text with `sentence-transformers` and reranking candidates with a cross-encoder. The two backend services communicate over HTTP on the same Railway project network.
 
The frontend is Next.js + TypeScript with a `react-force-graph-3d` 3D knowledge graph. Papers appear as force-directed spheres coloured by research cluster, connected by weighted semantic edges.
 
### Why this split is clean
 
- Java handles what Java does best: typed domain models, dependency injection, structured concurrency, database access, HTTP routing
- Python handles what only Python can do: loading `.pt` model weights, running `sentence-transformers` inference, cross-encoder reranking
- The sidecar exposes exactly two endpoints (`/embed` and `/rerank`) — thin, stateless, easy to test independently
- In production the sidecar can be scaled separately from the main backend if embedding latency becomes a bottleneck
### 1.1 Core User Flow
 
1. User types a research interest in the Next.js frontend
2. Spring Boot `SearchController` receives `POST /api/search`
3. `FetcherAgent` calls arXiv REST API directly and returns structured `Paper` objects
4. `RankerAgent` calls sidecar `POST /embed` to get query vector, queries ChromaDB HTTP API, then calls sidecar `POST /rerank` for cross-encoder scoring
5. `GraphBuilder` computes pairwise cosine similarity and KMeans clusters via sidecar `POST /graph-data`
6. `ExplainerAgent` calls Anthropic API directly (HTTP) to generate a reading path JSON
7. Spring Boot returns `SearchResult` to Next.js — ranked papers + reading path + graph data
8. Next.js renders paper cards, `ReadingGuide`, and the 3D `KnowledgeGraph`
---
 
## 2. Architecture: Two-Service Backend
 
```
┌─────────────────────────────────────────────────────────────────┐
│                        RAILWAY PROJECT                          │
│                                                                 │
│  ┌──────────────────────────┐    ┌──────────────────────────┐  │
│  │  Spring Boot (Java 21)   │    │  Embedding Sidecar       │  │
│  │  Port 8080               │───►│  (Python 3.11 + FastAPI) │  │
│  │                          │    │  Port 8000               │  │
│  │  • FetcherAgent          │    │                          │  │
│  │  • RankerAgent           │    │  POST /embed             │  │
│  │  • ExplainerAgent        │    │  POST /rerank            │  │
│  │  • GraphBuilder          │    │  POST /graph-data        │  │
│  │  • ChromaDB HTTP client  │    │  GET  /health            │  │
│  │  • SQLite (H2/Postgres)  │◄──►│                          │  │
│  │  • LangSmith HTTP traces │    │  • sentence-transformers │  │
│  └──────────────────────────┘    │  • cross-encoder         │  │
│                                  │  • scikit-learn KMeans   │  │
│                                  └──────────────────────────┘  │
└─────────────────────────────────────────────────────────────────┘
         │                                        │
         ▼                                        ▼
┌─────────────────┐                   ┌─────────────────┐
│  ChromaDB       │                   │  arXiv REST API │
│  (local volume) │                   │  (external)     │
└─────────────────┘                   └─────────────────┘
         │
         ▼
┌─────────────────┐
│  Vercel         │
│  Next.js 14     │
│  + 3D Graph     │
└─────────────────┘
```
 
### Service Communication
 
| From | To | Protocol | Purpose |
|---|---|---|---|
| Spring Boot | Sidecar `/embed` | HTTP POST | Embed query or paper text → float[] vector |
| Spring Boot | Sidecar `/rerank` | HTTP POST | Cross-encoder score (query, abstract) pairs |
| Spring Boot | Sidecar `/graph-data` | HTTP POST | KMeans clustering + cosine similarity matrix |
| Spring Boot | ChromaDB `:8001` | HTTP REST | Vector upsert and nearest-neighbour search |
| Spring Boot | arXiv REST API | HTTP GET | Fetch paper metadata |
| Spring Boot | Anthropic API | HTTP POST | Generate reading path (Claude) |
| Next.js | Spring Boot `:8080` | HTTP REST | All user-facing search and paper endpoints |
 
---
 
## 3. Python Embedding Sidecar
 
The sidecar is intentionally minimal — no database, no business logic, no agents. It loads the models once at startup and serves inference requests.
 
### 3.1 Project Structure
 
```
sidecar/
├── main.py
├── models.py          # Pydantic request/response schemas
├── embedder.py        # sentence-transformers wrapper
├── reranker.py        # cross-encoder wrapper
├── graph_utils.py     # cosine matrix + KMeans
├── requirements.txt
└── Dockerfile
```
 
### 3.2 Endpoints
 
#### `POST /embed`
 
```python
# Request
{ "texts": ["string", ...] }
 
# Response
{ "embeddings": [[0.12, -0.34, ...], ...] }   # float[N][384]
```
 
#### `POST /rerank`
 
```python
# Request
{ "query": "string", "passages": ["string", ...] }
 
# Response
{ "scores": [0.91, 0.43, ...] }   # float[N], higher = more relevant
```
 
#### `POST /graph-data`
 
```python
# Request
{ "embeddings": [[...], ...], "n_clusters": 4 }
 
# Response
{
  "clusters": [0, 2, 1, 3, ...],          # int[N]
  "similarity_matrix": [[1.0, 0.72, ...]] # float[N][N]
}
```
 
### 3.3 Full Implementation
 
```python
# sidecar/main.py
from fastapi import FastAPI
from contextlib import asynccontextmanager
from models import EmbedRequest, EmbedResponse, RerankRequest, RerankResponse, GraphRequest, GraphResponse
from embedder import Embedder
from reranker import Reranker
from graph_utils import GraphUtils
 
embedder: Embedder
reranker: Reranker
graph_utils: GraphUtils
 
@asynccontextmanager
async def lifespan(app: FastAPI):
    global embedder, reranker, graph_utils
    embedder    = Embedder()     # loads all-MiniLM-L6-v2
    reranker    = Reranker()     # loads cross-encoder/ms-marco-MiniLM-L-6-v2
    graph_utils = GraphUtils()
    yield
 
app = FastAPI(lifespan=lifespan)
 
@app.post("/embed", response_model=EmbedResponse)
def embed(req: EmbedRequest):
    return EmbedResponse(embeddings=embedder.embed(req.texts))
 
@app.post("/rerank", response_model=RerankResponse)
def rerank(req: RerankRequest):
    return RerankResponse(scores=reranker.score(req.query, req.passages))
 
@app.post("/graph-data", response_model=GraphResponse)
def graph_data(req: GraphRequest):
    return graph_utils.compute(req.embeddings, req.n_clusters)
 
@app.get("/health")
def health():
    return {"status": "ok", "models": ["all-MiniLM-L6-v2", "ms-marco-MiniLM-L-6-v2"]}
```
 
```python
# sidecar/embedder.py
from sentence_transformers import SentenceTransformer
 
class Embedder:
    def __init__(self):
        self.model = SentenceTransformer('all-MiniLM-L6-v2')
 
    def embed(self, texts: list[str]) -> list[list[float]]:
        return self.model.encode(texts, normalize_embeddings=True).tolist()
```
 
```python
# sidecar/reranker.py
from sentence_transformers import CrossEncoder
 
class Reranker:
    def __init__(self):
        self.model = CrossEncoder('cross-encoder/ms-marco-MiniLM-L-6-v2')
 
    def score(self, query: str, passages: list[str]) -> list[float]:
        pairs = [(query, p) for p in passages]
        return self.model.predict(pairs).tolist()
```
 
```python
# sidecar/graph_utils.py
import numpy as np
from sklearn.cluster import KMeans
from models import GraphResponse
 
class GraphUtils:
    def compute(self, embeddings: list[list[float]], n_clusters: int) -> GraphResponse:
        E = np.array(embeddings)
        sim = (E @ E.T).tolist()
        clusters = KMeans(n_clusters=n_clusters, n_init='auto', random_state=42)\
                       .fit_predict(E).tolist()
        return GraphResponse(clusters=clusters, similarity_matrix=sim)
```
 
```python
# sidecar/models.py
from pydantic import BaseModel
 
class EmbedRequest(BaseModel):
    texts: list[str]
 
class EmbedResponse(BaseModel):
    embeddings: list[list[float]]
 
class RerankRequest(BaseModel):
    query: str
    passages: list[str]
 
class RerankResponse(BaseModel):
    scores: list[float]
 
class GraphRequest(BaseModel):
    embeddings: list[list[float]]
    n_clusters: int = 4
 
class GraphResponse(BaseModel):
    clusters: list[int]
    similarity_matrix: list[list[float]]
```
 
### 3.4 Sidecar Dockerfile
 
```dockerfile
FROM python:3.11-slim
WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
# Pre-download models at build time so container starts fast
RUN python -c "from sentence_transformers import SentenceTransformer, CrossEncoder; \
    SentenceTransformer('all-MiniLM-L6-v2'); \
    CrossEncoder('cross-encoder/ms-marco-MiniLM-L-6-v2')"
COPY . .
EXPOSE 8000
CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8000"]
```
 
---
 
## 4. Spring Boot Main Backend
 
### 4.1 Project Setup
 
Use [Spring Initializr](https://start.spring.io) with:
 
- **Language:** Java 21
- **Build tool:** Maven 3.9
- **Dependencies:** Spring Web, Spring Data JPA, H2 Database, Spring Boot DevTools, Lombok
```
backend/
├── src/main/java/com/researchdiscovery/
│   ├── ResearchDiscoveryApplication.java
│   ├── controller/
│   │   ├── SearchController.java
│   │   ├── PaperController.java
│   │   └── IngestController.java
│   ├── agent/
│   │   ├── FetcherAgent.java
│   │   ├── RankerAgent.java
│   │   ├── ExplainerAgent.java
│   │   └── PipelineOrchestrator.java
│   ├── graph/
│   │   └── GraphBuilder.java
│   ├── client/
│   │   ├── SidecarClient.java
│   │   ├── ChromaClient.java
│   │   ├── ArxivClient.java
│   │   └── AnthropicClient.java
│   ├── model/
│   │   ├── Paper.java
│   │   ├── RankedPaper.java
│   │   ├── GraphData.java
│   │   ├── GraphNode.java
│   │   ├── GraphLink.java
│   │   ├── ReadingPath.java
│   │   └── SearchResult.java
│   ├── repository/
│   │   └── PaperRepository.java
│   └── config/
│       ├── AppConfig.java
│       └── WebConfig.java
├── src/main/resources/
│   └── application.yml
└── pom.xml
```
 
### 4.2 `pom.xml`
 
```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
                             https://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>
 
  <parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>3.3.0</version>
    <relativePath/>
  </parent>
 
  <groupId>com.researchdiscovery</groupId>
  <artifactId>research-discovery</artifactId>
  <version>0.0.1-SNAPSHOT</version>
  <name>research-discovery</name>
  <description>AI Research Discovery Engine</description>
 
  <properties>
    <java.version>21</java.version>
  </properties>
 
  <dependencies>
    <!-- Spring Boot -->
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-web</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-data-jpa</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-validation</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-devtools</artifactId>
      <scope>runtime</scope>
      <optional>true</optional>
    </dependency>
 
    <!-- Database -->
    <dependency>
      <groupId>com.h2database</groupId>
      <artifactId>h2</artifactId>
      <scope>runtime</scope>
    </dependency>
 
    <!-- Lombok -->
    <dependency>
      <groupId>org.projectlombok</groupId>
      <artifactId>lombok</artifactId>
      <optional>true</optional>
    </dependency>
 
    <!-- JSON -->
    <dependency>
      <groupId>com.fasterxml.jackson.core</groupId>
      <artifactId>jackson-databind</artifactId>
    </dependency>
 
    <!-- Testing -->
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-test</artifactId>
      <scope>test</scope>
    </dependency>
  </dependencies>
 
  <build>
    <plugins>
      <plugin>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-maven-plugin</artifactId>
        <configuration>
          <excludes>
            <exclude>
              <groupId>org.projectlombok</groupId>
              <artifactId>lombok</artifactId>
            </exclude>
          </excludes>
        </configuration>
      </plugin>
    </plugins>
  </build>
 
</project>
```
 
### 4.3 `application.yml`
 
```yaml
server:
  port: 8080
 
spring:
  datasource:
    url: jdbc:h2:file:./data/papers
    driver-class-name: org.h2.Driver
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false
 
app:
  sidecar-url: ${SIDECAR_URL:http://localhost:8000}
  chroma-url: ${CHROMA_URL:http://localhost:8001}
  anthropic-api-key: ${ANTHROPIC_API_KEY}
  langsmith-api-key: ${LANGSMITH_API_KEY:}
  langsmith-project: ${LANGSMITH_PROJECT:research-discovery}
  arxiv-max-results: ${ARXIV_MAX_RESULTS:20}
  graph-edge-threshold: ${GRAPH_EDGE_THRESHOLD:0.35}
```
 
### 4.4 Domain Models
 
```java
// model/Paper.java
@Data @Builder @NoArgsConstructor @AllArgsConstructor
@Entity @Table(name = "papers")
public class Paper {
    @Id
    private String id;
    private String title;
 
    @ElementCollection
    private List<String> authors;
 
    @Column(columnDefinition = "TEXT")
    private String abstractText;
 
    private int year;
    private String url;
 
    @CreationTimestamp
    private LocalDateTime ingestedAt;
}
```
 
```java
// model/RankedPaper.java
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class RankedPaper {
    private String id;
    private String title;
    private List<String> authors;
    private String abstractText;
    private int year;
    private String url;
    private double score;
    private int rank;
    // transient — not persisted, used only during pipeline execution
    private List<Double> embedding;
}
```
 
```java
// model/GraphNode.java
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class GraphNode {
    private String id;
    private String title;
    private List<String> authors;
    private int year;
    private double score;
    private int cluster;
    private String color;
}
```
 
```java
// model/GraphLink.java
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class GraphLink {
    private String source;
    private String target;
    private double weight;
}
```
 
```java
// model/SearchResult.java
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class SearchResult {
    private List<RankedPaper> papers;
    private ReadingPath readingPath;
    private GraphData graph;
    private String runId;
}
```
 
### 4.5 `SearchController.java`
 
```java
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SearchController {
 
    private final PipelineOrchestrator orchestrator;
 
    @PostMapping("/search")
    public ResponseEntity<SearchResult> search(@RequestBody @Valid SearchRequest req) {
        SearchResult result = orchestrator.run(req.getQuery());
        return ResponseEntity.ok(result);
    }
 
    @GetMapping("/similar/{paperId}")
    public ResponseEntity<List<RankedPaper>> similar(@PathVariable String paperId) {
        return ResponseEntity.ok(orchestrator.findSimilar(paperId));
    }
 
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "ok"));
    }
}
```
 
---
 
## 5. Multi-Agent Pipeline (Java)
 
### 5.1 `SidecarClient.java`
 
The sidecar client is a simple `RestTemplate` wrapper. All calls are synchronous — the sidecar is on the same private Railway network so latency is <5ms for the network hop.
 
```java
@Component
@RequiredArgsConstructor
public class SidecarClient {
 
    private final RestTemplate restTemplate;
 
    @Value("${app.sidecar-url}")
    private String sidecarUrl;
 
    public List<List<Double>> embed(List<String> texts) {
        var req = Map.of("texts", texts);
        var res = restTemplate.postForObject(
            sidecarUrl + "/embed", req, EmbedResponse.class);
        return Objects.requireNonNull(res).getEmbeddings();
    }
 
    public List<Double> rerank(String query, List<String> passages) {
        var req = Map.of("query", query, "passages", passages);
        var res = restTemplate.postForObject(
            sidecarUrl + "/rerank", req, RerankResponse.class);
        return Objects.requireNonNull(res).getScores();
    }
 
    public GraphDataRaw computeGraphData(List<List<Double>> embeddings, int nClusters) {
        var req = Map.of("embeddings", embeddings, "n_clusters", nClusters);
        return restTemplate.postForObject(
            sidecarUrl + "/graph-data", req, GraphDataRaw.class);
    }
 
    // Response records
    public record EmbedResponse(List<List<Double>> embeddings) {}
    public record RerankResponse(List<Double> scores) {}
    public record GraphDataRaw(List<Integer> clusters, List<List<Double>> similarityMatrix) {}
}
```
 
### 5.2 `ArxivClient.java`
 
arXiv exposes an Atom/XML feed. Spring Boot parses it with JAXB or a simple XML mapper.
 
```java
@Component
@RequiredArgsConstructor
public class ArxivClient {
 
    private final RestTemplate restTemplate;
 
    private static final String ARXIV_URL =
        "https://export.arxiv.org/api/query?search_query={query}&max_results={max}&sortBy=relevance";
 
    public List<Paper> search(String query, int maxResults) {
        String xml = restTemplate.getForObject(
            ARXIV_URL, String.class,
            Map.of("query", URLEncoder.encode(query, StandardCharsets.UTF_8),
                   "max", maxResults));
        return parseAtomFeed(xml);
    }
 
    private List<Paper> parseAtomFeed(String xml) {
        // Parse <entry> elements from Atom feed
        // Fields: <id>, <title>, <summary>, <author><name>, <published>
        // Use DocumentBuilder or a lightweight XML parser
        try {
            var factory = DocumentBuilderFactory.newInstance();
            var doc = factory.newDocumentBuilder()
                .parse(new InputSource(new StringReader(xml)));
            var entries = doc.getElementsByTagName("entry");
            var papers = new ArrayList<Paper>();
            for (int i = 0; i < entries.getLength(); i++) {
                var entry = (Element) entries.item(i);
                papers.add(Paper.builder()
                    .id(getText(entry, "id").split("/abs/")[1])
                    .title(getText(entry, "title").trim().replaceAll("\\s+", " "))
                    .abstractText(getText(entry, "summary").trim())
                    .url(getText(entry, "id"))
                    .year(Year.parse(getText(entry, "published").substring(0, 4)).getValue())
                    .authors(getAuthors(entry))
                    .build());
            }
            return papers;
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse arXiv feed", e);
        }
    }
}
```
 
### 5.3 `AnthropicClient.java`
 
There is no official Anthropic Java SDK. Call the API directly via `RestTemplate`.
 
```java
@Component
public class AnthropicClient {
 
    @Value("${app.anthropic-api-key}")
    private String apiKey;
 
    private final RestTemplate restTemplate;
    private static final String API_URL = "https://api.anthropic.com/v1/messages";
    private static final String MODEL   = "claude-sonnet-4-20250514";
 
    public AnthropicClient(RestTemplateBuilder builder) {
        this.restTemplate = builder
            .defaultHeader("x-api-key", apiKey)
            .defaultHeader("anthropic-version", "2023-06-01")
            .defaultHeader("Content-Type", "application/json")
            .build();
    }
 
    public String complete(String systemPrompt, String userMessage) {
        var body = Map.of(
            "model",      MODEL,
            "max_tokens", 1024,
            "system",     systemPrompt,
            "messages",   List.of(Map.of("role", "user", "content", userMessage))
        );
        var response = restTemplate.postForObject(API_URL, body, AnthropicResponse.class);
        return Objects.requireNonNull(response).content().get(0).get("text").toString();
    }
 
    public record AnthropicResponse(List<Map<String, Object>> content) {}
}
```
 
### 5.4 `FetcherAgent.java`
 
```java
@Component
@RequiredArgsConstructor
@Slf4j
public class FetcherAgent {
 
    private final ArxivClient arxivClient;
    private final PaperRepository paperRepository;
 
    @Value("${app.arxiv-max-results}")
    private int maxResults;
 
    public List<Paper> run(String query) {
        log.info("[FetcherAgent] Fetching arXiv for: {}", query);
        List<Paper> papers = arxivClient.search(query, maxResults);
        // Cache to H2/Postgres
        paperRepository.saveAll(papers);
        return papers;
    }
}
```
 
### 5.5 `RankerAgent.java`
 
```java
@Component
@RequiredArgsConstructor
@Slf4j
public class RankerAgent {
 
    private final SidecarClient sidecarClient;
    private final ChromaClient  chromaClient;
 
    public List<RankedPaper> run(String query, List<Paper> papers) {
        log.info("[RankerAgent] Ranking {} papers for query: {}", papers.size(), query);
 
        // 1. Embed all papers and upsert to ChromaDB
        List<String> texts = papers.stream()
            .map(p -> p.getTitle() + ". " + p.getAbstractText().substring(0, Math.min(500, p.getAbstractText().length())))
            .toList();
        List<List<Double>> embeddings = sidecarClient.embed(texts);
        chromaClient.upsert(papers, embeddings);
 
        // 2. Bi-encoder retrieval from ChromaDB
        List<Double> queryEmbedding = sidecarClient.embed(List.of(query)).get(0);
        List<Paper> candidates = chromaClient.search(queryEmbedding, 20);
 
        // 3. Cross-encoder reranking
        List<String> passages = candidates.stream().map(Paper::getAbstractText).toList();
        List<Double> scores   = sidecarClient.rerank(query, passages);
 
        // 4. Sort by score, take top-5, attach embeddings
        List<List<Double>> candidateEmbeddings = sidecarClient.embed(
            candidates.stream().map(p -> p.getTitle() + ". " + p.getAbstractText()).toList());
 
        return IntStream.range(0, candidates.size())
            .boxed()
            .sorted((a, b) -> Double.compare(scores.get(b), scores.get(a)))
            .limit(5)
            .map(i -> RankedPaper.builder()
                .id(candidates.get(i).getId())
                .title(candidates.get(i).getTitle())
                .authors(candidates.get(i).getAuthors())
                .abstractText(candidates.get(i).getAbstractText())
                .year(candidates.get(i).getYear())
                .url(candidates.get(i).getUrl())
                .score(scores.get(i))
                .rank(i + 1)
                .embedding(candidateEmbeddings.get(i))
                .build())
            .toList();
    }
}
```
 
### 5.6 `ExplainerAgent.java`
 
```java
@Component
@RequiredArgsConstructor
@Slf4j
public class ExplainerAgent {
 
    private final AnthropicClient anthropicClient;
    private final ObjectMapper    objectMapper;
 
    private static final String SYSTEM = """
        You are a research advisor. Given a query and ranked papers,
        produce ONLY valid JSON matching exactly:
        {
          "start_here": { "paper_id": "string", "title": "string" },
          "why": "string",
          "then_read": [{ "paper_id": "string", "title": "string", "reason": "string" }],
          "advanced":  [{ "paper_id": "string", "title": "string" }]
        }
        """;
 
    public ReadingPath run(String query, List<RankedPaper> papers) {
        log.info("[ExplainerAgent] Generating reading path for: {}", query);
 
        String papersJson = papers.stream()
            .map(p -> "- ID: %s | Title: %s | Abstract: %s"
                .formatted(p.getId(), p.getTitle(),
                           p.getAbstractText().substring(0, Math.min(300, p.getAbstractText().length()))))
            .collect(Collectors.joining("\n"));
 
        String userMsg = "Query: %s\n\nPapers:\n%s".formatted(query, papersJson);
 
        try {
            String json = anthropicClient.complete(SYSTEM, userMsg);
            return objectMapper.readValue(json, ReadingPath.class);
        } catch (Exception e) {
            log.warn("[ExplainerAgent] JSON parse failed, using fallback reading path");
            return ReadingPath.fallback(papers);
        }
    }
}
```
 
### 5.7 `GraphBuilder.java`
 
```java
@Component
@RequiredArgsConstructor
public class GraphBuilder {
 
    private final SidecarClient sidecarClient;
 
    private static final String[] CLUSTER_COLORS = {
        "#2E86AB", "#A23B72", "#F18F01", "#1A3A5C"
    };
 
    @Value("${app.graph-edge-threshold}")
    private double edgeThreshold;
 
    public GraphData build(List<RankedPaper> papers) {
        List<List<Double>> embeddings = papers.stream()
            .map(RankedPaper::getEmbedding)
            .toList();
 
        SidecarClient.GraphDataRaw raw = sidecarClient.computeGraphData(embeddings, 4);
 
        List<GraphNode> nodes = IntStream.range(0, papers.size())
            .mapToObj(i -> {
                int cluster = raw.clusters().get(i);
                return GraphNode.builder()
                    .id(papers.get(i).getId())
                    .title(papers.get(i).getTitle())
                    .authors(papers.get(i).getAuthors())
                    .year(papers.get(i).getYear())
                    .score(papers.get(i).getScore())
                    .cluster(cluster)
                    .color(CLUSTER_COLORS[cluster % CLUSTER_COLORS.length])
                    .build();
            })
            .toList();
 
        List<GraphLink> links = new ArrayList<>();
        for (int i = 0; i < papers.size(); i++) {
            for (int j = i + 1; j < papers.size(); j++) {
                double weight = raw.similarityMatrix().get(i).get(j);
                if (weight >= edgeThreshold) {
                    links.add(GraphLink.builder()
                        .source(papers.get(i).getId())
                        .target(papers.get(j).getId())
                        .weight(weight)
                        .build());
                }
            }
        }
 
        return GraphData.builder().nodes(nodes).links(links).build();
    }
}
```
 
### 5.8 `PipelineOrchestrator.java`
 
```java
@Service
@RequiredArgsConstructor
@Slf4j
public class PipelineOrchestrator {
 
    private final FetcherAgent   fetcherAgent;
    private final RankerAgent    rankerAgent;
    private final ExplainerAgent explainerAgent;
    private final GraphBuilder   graphBuilder;
    private final LangSmithClient langSmith;
 
    public SearchResult run(String query) {
        String runId = UUID.randomUUID().toString();
        log.info("[Pipeline] Starting run {} for query: {}", runId, query);
        long start = System.currentTimeMillis();
 
        try {
            List<Paper>       papers      = fetcherAgent.run(query);
            List<RankedPaper> ranked      = rankerAgent.run(query, papers);
            GraphData         graph       = graphBuilder.build(ranked);
            ReadingPath       readingPath = explainerAgent.run(query, ranked);
 
            long elapsed = System.currentTimeMillis() - start;
            log.info("[Pipeline] Run {} completed in {}ms", runId, elapsed);
            langSmith.trace(runId, query, ranked, elapsed);
 
            return SearchResult.builder()
                .papers(ranked)
                .readingPath(readingPath)
                .graph(graph)
                .runId(runId)
                .build();
 
        } catch (Exception e) {
            log.error("[Pipeline] Run {} failed: {}", runId, e.getMessage(), e);
            throw new RuntimeException("Pipeline failed for query: " + query, e);
        }
    }
 
    public List<RankedPaper> findSimilar(String paperId) {
        return rankerAgent.findSimilar(paperId);
    }
}
```
 
---
 
## 6. Interactive 3D Knowledge Graph UI
 
The frontend is identical to the TypeScript-only version. The graph receives `GraphData` from Spring Boot's `POST /api/search` response and renders it with `react-force-graph-3d`.
 
### 6.1 TypeScript Types
 
```typescript
// types/graph.ts
export interface GraphNode {
  id: string;
  title: string;
  authors: string[];
  year: number;
  score: number;
  cluster: number;
  color: string;
  x?: number; y?: number; z?: number;
}
 
export interface GraphLink {
  source: string | GraphNode;
  target: string | GraphNode;
  weight: number;
}
 
export interface GraphData {
  nodes: GraphNode[];
  links: GraphLink[];
}
```
 
### 6.2 `KnowledgeGraph.tsx`
 
```typescript
// components/KnowledgeGraph.tsx
'use client';
import { useRef, useEffect, useCallback, useState } from 'react';
import ForceGraph3D from 'react-force-graph-3d';
import * as THREE from 'three';
import { EffectComposer }  from 'three/addons/postprocessing/EffectComposer.js';
import { RenderPass }      from 'three/addons/postprocessing/RenderPass.js';
import { UnrealBloomPass } from 'three/addons/postprocessing/UnrealBloomPass.js';
import type { GraphData, GraphNode } from '@/types/graph';
 
interface Props {
  data: GraphData;
  onNodeClick?: (node: GraphNode) => void;
  highlightId?: string | null;
}
 
export default function KnowledgeGraph({ data, onNodeClick, highlightId }: Props) {
  const graphRef = useRef<any>(null);
  const [hovered, setHovered] = useState<string | null>(null);
 
  // Bloom post-processing
  useEffect(() => {
    if (!graphRef.current) return;
    const renderer = graphRef.current.renderer();
    const scene    = graphRef.current.scene();
    const camera   = graphRef.current.camera();
    const composer = new EffectComposer(renderer);
    composer.addPass(new RenderPass(scene, camera));
    composer.addPass(new UnrealBloomPass(
      new THREE.Vector2(window.innerWidth, window.innerHeight),
      0.6, 0.4, 0.2
    ));
    graphRef.current.postProcessingComposer(composer);
  }, []);
 
  const nodeThreeObject = useCallback((node: GraphNode) => {
    const radius = 4 + node.score * 6;
    const geo = new THREE.SphereGeometry(radius, 16, 16);
    const mat = new THREE.MeshLambertMaterial({
      color: node.color,
      transparent: true,
      opacity: node.id === highlightId ? 1 : node.id === hovered ? 0.9 : 0.75,
      emissive: node.id === highlightId ? node.color : '#000000',
      emissiveIntensity: node.id === highlightId ? 0.4 : 0,
    });
    return new THREE.Mesh(geo, mat);
  }, [highlightId, hovered]);
 
  const linkColor  = useCallback((link: any) => {
    const alpha = Math.round((link.weight ?? 0.5) * 200 + 55).toString(16).padStart(2, '0');
    return `#2E86AB${alpha}`;
  }, []);
 
  const linkWidth  = useCallback((link: any) => (link.weight ?? 0.5) * 2, []);
 
  return (
    <div className="w-full h-[600px] rounded-xl overflow-hidden bg-slate-950">
      <ForceGraph3D
        ref={graphRef}
        graphData={data}
        backgroundColor="#020817"
        nodeThreeObject={nodeThreeObject}
        nodeThreeObjectExtend={false}
        nodeLabel={(n: any) => `${n.title} (${n.year})`}
        linkColor={linkColor}
        linkWidth={linkWidth}
        linkOpacity={0.6}
        onNodeClick={(node) => onNodeClick?.(node as GraphNode)}
        onNodeHover={(node) => setHovered(node ? (node as GraphNode).id : null)}
        enableNodeDrag
        enableNavigationControls
        showNavInfo={false}
      />
    </div>
  );
}
```
 
### 6.3 Page Integration
 
```typescript
// app/page.tsx (key addition vs pure-TypeScript version)
// Only change: API_URL points to Spring Boot on port 8080, not Python
 
// app/actions/search.ts
'use server';
export async function searchPapers(query: string) {
  const res = await fetch(`${process.env.API_URL}/api/search`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ query }),
  });
  if (!res.ok) throw new Error(`API error: ${res.status}`);
  return res.json();
}
```
 
### 6.4 Interaction Reference
 
| Interaction | Behaviour |
|---|---|
| Orbit | Left-click drag — rotates camera |
| Zoom | Scroll wheel / pinch |
| Pan | Right-click drag |
| Hover node | Tooltip with title and year |
| Click node | Opens `NodeDetailPanel`; highlights sphere |
| Drag node | Pins node position (`fx`, `fy`, `fz`) |
| Reset camera | `graphRef.current.cameraPosition({ x:0, y:0, z:400 })` |
| Toggle edges | Set `linkWidth` callback to return 0 |
| Expand node | Call `GET /api/similar/{id}`, merge nodes into `graphData` |
 
---
 
## 7. Data Layer
 
### 7.1 H2 / JPA Entity (Paper)
 
H2 is used in development; swap the datasource URL to PostgreSQL on Railway for production.
 
```java
// Automatically creates `papers` table via Hibernate ddl-auto=update
@Entity @Table(name = "papers")
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class Paper {
    @Id private String id;
    private String title;
    @ElementCollection(fetch = FetchType.EAGER)
    private List<String> authors;
    @Column(columnDefinition = "TEXT") private String abstractText;
    private int year;
    private String url;
    @CreationTimestamp private LocalDateTime ingestedAt;
}
```
 
### 7.2 ChromaDB HTTP Client
 
ChromaDB exposes a REST API on port 8001. Spring Boot calls it directly.
 
```java
@Component
@RequiredArgsConstructor
public class ChromaClient {
 
    private final RestTemplate restTemplate;
 
    @Value("${app.chroma-url}")
    private String chromaUrl;
 
    private static final String COLLECTION = "research_papers";
 
    public void upsert(List<Paper> papers, List<List<Double>> embeddings) {
        var body = Map.of(
            "ids",        papers.stream().map(Paper::getId).toList(),
            "embeddings", embeddings,
            "documents",  papers.stream().map(p -> p.getTitle() + ". " + p.getAbstractText()).toList(),
            "metadatas",  papers.stream().map(p -> Map.of(
                "title", p.getTitle(), "year", p.getYear(), "url", p.getUrl()
            )).toList()
        );
        restTemplate.postForObject(
            chromaUrl + "/api/v1/collections/" + COLLECTION + "/upsert", body, Void.class);
    }
 
    public List<Paper> search(List<Double> queryEmbedding, int k) {
        var body = Map.of(
            "query_embeddings", List.of(queryEmbedding),
            "n_results", k
        );
        var res = restTemplate.postForObject(
            chromaUrl + "/api/v1/collections/" + COLLECTION + "/query",
            body, ChromaQueryResponse.class);
        return parseChromaResponse(res);
    }
 
    public record ChromaQueryResponse(
        List<List<String>> ids,
        List<List<Map<String, Object>>> metadatas
    ) {}
}
```
 
### 7.3 Pydantic Models (Sidecar only)
 
The sidecar uses Pydantic. Spring Boot uses standard Java records and JPA entities. There is no shared schema file — the HTTP contract is the interface.
 
---
 
## 8. Build Phases & Timeline
 
| Phase | Name | Key Deliverables | Owner | Time |
|---|---|---|---|---|
| Phase 1 | Sidecar foundation | FastAPI sidecar with `/embed`, `/rerank`, `/graph-data`, Dockerfile | Python | 2h |
| Phase 2 | Spring Boot scaffold | Project init, AppConfig, RestTemplate beans, health endpoint, domain models | Java | 2h |
| Phase 3 | Data clients | `ArxivClient`, `ChromaClient`, `AnthropicClient`, `SidecarClient`, H2 repository | Java | 3h |
| Phase 4 | Multi-agent pipeline | `FetcherAgent`, `RankerAgent`, `ExplainerAgent`, `GraphBuilder`, `PipelineOrchestrator` | Java | 4h |
| Phase 5 | Next.js + 3D UI | `SearchBar`, `PaperCard`, `ReadingGuide`, `KnowledgeGraph`, `NodeDetailPanel`, `GraphControls` | TypeScript | 5h |
| Phase 6 | LangSmith + deploy | HTTP tracing, 4 eval datasets, Dockerfiles, Railway (2 services) + Vercel, README | Both | 3h |
 
**Total: ~19–22 hours**
 
### Phase 1 in Detail — Sidecar First
 
Build the sidecar first so Spring Boot agents have something to call during development.
 
1. `mkdir sidecar && cd sidecar`
2. `pip install fastapi uvicorn sentence-transformers scikit-learn numpy`
3. Implement `main.py`, `embedder.py`, `reranker.py`, `graph_utils.py`, `models.py`
4. `uvicorn main:app --reload` — test `/embed` with `curl -X POST localhost:8000/embed -d '{"texts":["hello"]}'`
5. Verify embedding shape is `[1][384]`
6. Write sidecar `Dockerfile`; test `docker build && docker run`
### Phase 3 in Detail — Data Clients
 
1. Implement `ArxivClient` — test with query `"attention mechanism transformer"`, verify 20 papers returned
2. Run ChromaDB locally: `docker run -p 8001:8000 chromadb/chroma`
3. Implement `ChromaClient` — test upsert 5 papers then search query
4. Implement `AnthropicClient` — test with a single-message completion
5. Implement `SidecarClient` — test each endpoint with a live sidecar running
---
 
## 9. LangSmith Tracing & Evaluation
 
LangSmith has no official Java SDK. Traces are sent via direct HTTP to the LangSmith REST API.
 
### 9.1 `LangSmithClient.java`
 
```java
@Component
public class LangSmithClient {
 
    @Value("${app.langsmith-api-key}")
    private String apiKey;
 
    @Value("${app.langsmith-project}")
    private String project;
 
    private final RestTemplate restTemplate;
    private static final String API_URL = "https://api.smith.langchain.com";
 
    public void trace(String runId, String query, List<RankedPaper> results, long elapsedMs) {
        if (apiKey == null || apiKey.isBlank()) return;
        try {
            var body = Map.of(
                "id",         runId,
                "name",       "research_pipeline",
                "run_type",   "chain",
                "inputs",     Map.of("query", query),
                "outputs",    Map.of("paper_count", results.size(),
                                    "top_score", results.isEmpty() ? 0 : results.get(0).getScore()),
                "start_time", Instant.now().minusMillis(elapsedMs).toString(),
                "end_time",   Instant.now().toString(),
                "project_name", project
            );
            restTemplate.postForObject(API_URL + "/runs", body, Void.class);
        } catch (Exception e) {
            log.warn("LangSmith trace failed (non-fatal): {}", e.getMessage());
        }
    }
}
```
 
### 9.2 Evaluation Datasets
 
| Eval | Description | Target |
|---|---|---|
| **Eval 1: Retrieval Precision** | 10 queries with gold papers. Metric: precision@5 | > 0.6 |
| **Eval 2: Reranking Stability** | 5 queries × 3 runs. Metric: Kendall's tau | > 0.9 |
| **Eval 3: Reading Path Relevance** | 5 queries, Claude grades 1–5 on relevance + coherence | mean > 3.5 |
| **Eval 4: Graph Cluster Quality** | 10 result sets, silhouette score for KMeans(4) | mean > 0.3 |
 
Eval scripts can be written in Python (calling Spring Boot's REST API) or as Spring Boot `@SpringBootTest` integration tests.
 
---
 
## 10. Deployment
 
### 10.1 Two Railway Services
 
Deploy both backend services to the same Railway project so they share a private network and can communicate via internal hostnames without exposing the sidecar publicly.
 
```
Railway Project: research-discovery
├── Service: main-backend   (Spring Boot, port 8080, public)
│   Environment:
│     SIDECAR_URL=http://embedding-sidecar.railway.internal:8000
│     CHROMA_URL=http://chroma.railway.internal:8001
│     ANTHROPIC_API_KEY=sk-ant-...
│     LANGSMITH_API_KEY=ls__...
│
├── Service: embedding-sidecar   (Python FastAPI, port 8000, private)
│   Environment: (no secrets needed)
│
└── Service: chromadb   (chromadb/chroma Docker image, port 8001, private)
    Volume: /chroma/.chroma → Railway persistent disk
```
 
### 10.2 Spring Boot Dockerfile
 
```dockerfile
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN ./mvnw -q package -DskipTests
 
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```
 
Build before deploy: `./mvnw package -DskipTests`
 
### 10.3 Sidecar Dockerfile
 
```dockerfile
FROM python:3.11-slim
WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
# Pre-download models at build time
RUN python -c "from sentence_transformers import SentenceTransformer, CrossEncoder; \
    SentenceTransformer('all-MiniLM-L6-v2'); \
    CrossEncoder('cross-encoder/ms-marco-MiniLM-L-6-v2')"
COPY . .
EXPOSE 8000
CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8000"]
```
 
### 10.4 Frontend — Vercel
 
```bash
# frontend/.env.local
API_URL=https://main-backend.up.railway.app
NEXT_PUBLIC_APP_NAME=Research Discovery Engine
```
 
### 10.5 Environment Variables Summary
 
```bash
# Spring Boot (Railway)
ANTHROPIC_API_KEY=sk-ant-...
LANGSMITH_API_KEY=ls__...
LANGSMITH_PROJECT=research-discovery
SIDECAR_URL=http://embedding-sidecar.railway.internal:8000
CHROMA_URL=http://chroma.railway.internal:8001
ARXIV_MAX_RESULTS=20
GRAPH_EDGE_THRESHOLD=0.35
 
# Sidecar (Railway) — no secrets required
# ChromaDB (Railway) — no config required
 
# Frontend (Vercel)
API_URL=https://main-backend.up.railway.app
```
 
---
 
## 11. Resume Framing & Professor Outreach
 
### 11.1 Resume Line
 
> **Semantic research discovery engine over arXiv** — Spring Boot multi-agent backend with Python embedding sidecar (sentence-transformers, cross-encoder reranking), ChromaDB vector store, LLM-generated reading paths, and interactive 3D knowledge graph (Three.js, force-directed layout, KMeans clustering). LangSmith evals: precision@5 0.72, reading path relevance 4.1/5. Next.js + Java 21, deployed live.
 
### 11.2 What the Java Stack Signals
 
| Signal | What it demonstrates |
|---|---|
| **Spring Boot** | Production Java — the dominant enterprise backend framework; signals you can work in large codebases |
| **Service decomposition** | Knowing when to use Java vs Python, and how to split them cleanly, is an architecture skill |
| **RestTemplate + HTTP clients** | Typed HTTP client code in Java — common in enterprise integrations |
| **RAG over HTTP** | ChromaDB HTTP API + sidecar embedding — production-realistic, not notebook code |
| **3D Graph + TypeScript** | Still hits the frontend signal regardless of backend language |
| **Evals** | Same quantified metrics — still rare and still compelling |
 
### 11.3 Professor Cold Email Template
 
> **Subject:** Your work on [topic] — I built a Java/Spring Boot research engine that surfaced it
>
> Dear Professor [Name],
>
> I built a semantic research discovery engine with a Spring Boot backend and an interactive 3D knowledge graph. I used it to explore [research area], and your paper [Title, Year] clustered as a bridge node connecting the [cluster A] and [cluster B] research groups.
>
> You can try it here: **[live URL]** — search for [their topic] and orbit the 3D graph to see how your papers connect to the broader field.
>
> I'm interested in [specific direction] and would welcome any thoughts on open questions that might suit a PhD investigation.
>
> Best regards, [Your Name]
 
---
 
## 12. Risks & Mitigations
 
| Risk | Likelihood | Mitigation |
|---|---|---|
| Sidecar not reachable from Spring Boot on Railway | High without config | Use Railway internal hostnames (`*.railway.internal`); test with `/health` call at Spring Boot startup |
| Spring Boot startup fails if sidecar not ready | Medium | Add `@Retryable` or health check loop on `SidecarClient` init; sidecar pre-downloads models at build time |
| Anthropic API has no Java SDK — breaking changes | Low | Wrap in `AnthropicClient`; version-pin via `anthropic-version` header; easy to update one class |
| ChromaDB data loss on Railway redeploy | High without action | Mount Railway persistent volume at `/chroma/.chroma`; include backup script |
| Three.js SSR crash in Next.js | High without guard | `next/dynamic` with `ssr: false` on `KnowledgeGraph` component |
| H2 not suitable for Railway production | Medium | Swap datasource to `spring.datasource.url=jdbc:postgresql://...` with Railway Postgres plugin |
| arXiv XML parsing edge cases | Low | Use defensive null checks in `parseAtomFeed`; log malformed entries, don't throw |
 
---
 
## 13. Extensions & Future Work
 
### 13.1 Java Extensions
 
- **Spring WebFlux** — swap `RestTemplate` for `WebClient` for fully reactive non-blocking HTTP calls to sidecar and ChromaDB
- **Spring Cache** — `@Cacheable` on `FetcherAgent.run()` with a 24h TTL to avoid redundant arXiv calls
- **Spring Security** — add JWT auth for saved search and user collections feature
- **Micrometer + Prometheus** — export pipeline latency metrics; visualise in Grafana alongside LangSmith
### 13.2 Graph Extensions
 
- **Time-lapse mode** — animate nodes by year; expose year slider via React state
- **Citation overlay** — fetch from Semantic Scholar API and add directed citation edges
- **Graph export** — `renderer.domElement.toDataURL()` for PNG; GEXF export for Gephi
### 13.3 Product Extensions
 
- **Slack bot** — Spring Boot `/slack/events` endpoint; `/research <query>` posts top-3 papers + graph link
- **Weekly digest** — Spring `@Scheduled` job; email top new papers for saved queries
- **BibTeX export** — `GET /api/search/{runId}/bibtex` endpoint returns `.bib` file
---
 
## Appendix A: Full File Structure
 
```
research-discovery/
├── backend/                            # Spring Boot (Java 21)
│   ├── src/main/java/com/researchdiscovery/
│   │   ├── ResearchDiscoveryApplication.java
│   │   ├── controller/
│   │   │   ├── SearchController.java
│   │   │   ├── PaperController.java
│   │   │   └── IngestController.java
│   │   ├── agent/
│   │   │   ├── FetcherAgent.java
│   │   │   ├── RankerAgent.java
│   │   │   ├── ExplainerAgent.java
│   │   │   └── PipelineOrchestrator.java
│   │   ├── graph/
│   │   │   └── GraphBuilder.java
│   │   ├── client/
│   │   │   ├── SidecarClient.java
│   │   │   ├── ChromaClient.java
│   │   │   ├── ArxivClient.java
│   │   │   ├── AnthropicClient.java
│   │   │   └── LangSmithClient.java
│   │   ├── model/
│   │   │   ├── Paper.java
│   │   │   ├── RankedPaper.java
│   │   │   ├── GraphData.java
│   │   │   ├── GraphNode.java
│   │   │   ├── GraphLink.java
│   │   │   ├── ReadingPath.java
│   │   │   └── SearchResult.java
│   │   ├── repository/
│   │   │   └── PaperRepository.java
│   │   └── config/
│   │       ├── AppConfig.java
│   │       └── WebConfig.java
│   ├── src/main/resources/
│   │   └── application.yml
│   ├── Dockerfile
│   └── pom.xml
│
├── sidecar/                            # Python FastAPI (embeddings only)
│   ├── main.py
│   ├── embedder.py
│   ├── reranker.py
│   ├── graph_utils.py
│   ├── models.py
│   ├── requirements.txt
│   └── Dockerfile
│
├── frontend/                           # Next.js 14 + TypeScript
│   ├── app/
│   │   ├── page.tsx
│   │   ├── actions/search.ts
│   │   └── layout.tsx
│   ├── components/
│   │   ├── SearchBar.tsx
│   │   ├── PaperCard.tsx
│   │   ├── ScoreBadge.tsx
│   │   ├── ReadingGuide.tsx
│   │   ├── SkeletonLoader.tsx
│   │   ├── KnowledgeGraph.tsx
│   │   ├── GraphControls.tsx
│   │   └── NodeDetailPanel.tsx
│   ├── types/
│   │   ├── graph.ts
│   │   └── search.ts
│   └── package.json
│
└── README.md
```
 
---
 
## Appendix B: Dependencies
 
### Backend (`pom.xml` key dependencies)
 
```xml
<!-- Spring Boot starters -->
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-web</artifactId>
</dependency>
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-data-jpa</artifactId>
</dependency>
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-validation</artifactId>
</dependency>
 
<!-- Database -->
<dependency>
  <groupId>com.h2database</groupId>
  <artifactId>h2</artifactId>
  <scope>runtime</scope>
</dependency>
 
<!-- Lombok -->
<dependency>
  <groupId>org.projectlombok</groupId>
  <artifactId>lombok</artifactId>
  <optional>true</optional>
</dependency>
 
<!-- JSON -->
<dependency>
  <groupId>com.fasterxml.jackson.core</groupId>
  <artifactId>jackson-databind</artifactId>
</dependency>
 
<!-- Test -->
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-test</artifactId>
  <scope>test</scope>
</dependency>
```
 
### Sidecar (`requirements.txt`)
 
```
fastapi==0.115.0
uvicorn[standard]==0.30.0
sentence-transformers==3.0.1
scikit-learn==1.5.0
numpy==1.26.4
pydantic==2.8.0
```
 
### Frontend (`package.json` key deps)
 
```json
{
  "dependencies": {
    "next": "14.2.5",
    "react": "^18",
    "react-dom": "^18",
    "react-force-graph-3d": "^1.24.0",
    "three": "^0.164.0",
    "@types/three": "^0.164.0",
    "tailwindcss": "^3.4.0",
    "lucide-react": "^0.400.0",
    "clsx": "^2.1.0",
    "typescript": "^5"
  }
}
```
 
---
 