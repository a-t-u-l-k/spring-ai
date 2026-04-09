# Spring AI RAG Pipeline Demo (with Web UI)

This project is a **hands-on RAG reference implementation** using Spring AI. It includes:

- Runtime-switchable retrieval backend (`in-memory` ↔ `oracle`)
- Full RAG pipeline (ingest → retrieve → rerank → generate → cite)
- Browser UI for upload, property tuning, querying, and evaluation
- Evaluation output with standard retrieval metrics

---

## 1) RAG Theory & Terminology (Quick Learning Section)

### What is RAG?
**Retrieval-Augmented Generation (RAG)** is a pattern where an LLM first gets external context (retrieved from docs), then generates an answer grounded on that context.

Typical flow:

`Query → Retrieve → Re-rank → Assemble Context → Generate → Cite`

### Why RAG?
- Better factual grounding than prompt-only approaches
- Domain adaptation without full fine-tuning
- Easier to keep knowledge up-to-date (re-ingest docs)

### Core concepts used in this project

1. **Chunking**
   - Splits long docs into smaller overlapping segments
   - Enables better retrieval granularity
   - Implemented in: `src/main/java/com/example/rag/pipeline/Chunker.java`

2. **Metadata filtering**
   - Restricts retrieval by attributes (`category`, `source`)
   - Useful for tenant-specific/domain-specific searching
   - Used in: `src/main/java/com/example/rag/service/InMemoryRetrievalStore.java`

3. **Query transformation**
   - Query rewrite + expansion to improve recall
   - Implemented in: `src/main/java/com/example/rag/pipeline/QueryTransformer.java`

4. **Two-stage ranking / re-ranking**
   - First-pass retrieval gathers candidates
   - Re-ranker reorders candidates for better precision
   - Implemented in: `src/main/java/com/example/rag/pipeline/Reranker.java`

5. **Grounded generation + citations**
   - LLM gets only retrieved context and returns answer with source snippets
   - Implemented in: `src/main/java/com/example/rag/service/RagPipelineService.java`

6. **Evaluation metrics**
   - **Precision@K**: how many retrieved docs are relevant among top-K
   - **Recall@K**: how many relevant docs were retrieved
   - **MRR**: rank quality of first relevant result
   - **Faithfulness proxy**: lexical overlap against expected answer
   - Implemented in: `src/main/java/com/example/rag/service/RagPipelineService.java` (`evaluate`)

---

## 2) Architecture Overview (Code Map)

### Entry and configuration
- App boot + API key fallback from `~/.codex/auth.json`:
  - `src/main/java/com/example/rag/RagDemoApplication.java`
- Runtime RAG properties:
  - `src/main/java/com/example/rag/config/RagProperties.java`
  - `src/main/java/com/example/rag/config/AppConfig.java`
- YAML defaults:
  - `src/main/resources/application.yml`

### Retrieval backends
- Store abstraction:
  - `src/main/java/com/example/rag/service/RetrievalStore.java`
- In-memory implementation:
  - `src/main/java/com/example/rag/service/InMemoryRetrievalStore.java`
- Oracle implementation (starter + MERGE + placeholder vector search):
  - `src/main/java/com/example/rag/service/OracleRetrievalStore.java`
- Dynamic runtime switch based on property:
  - `src/main/java/com/example/rag/service/DynamicRetrievalStore.java`

### Pipeline orchestration
- End-to-end ingest/query/eval logic:
  - `src/main/java/com/example/rag/service/RagPipelineService.java`

### API layer
- REST endpoints:
  - `src/main/java/com/example/rag/controller/RagController.java`

### Web UI
- Single-page static UI:
  - `src/main/resources/static/index.html`

### Seed docs + DB schema helper
- Seed corpus:
  - `src/main/resources/docs/rag-basics.md`
  - `src/main/resources/docs/rag-advanced.md`
- Oracle schema template:
  - `src/main/resources/db/oracle-vector-schema.sql`

---

## 3) Setup and Run (Step-by-step)

### Prerequisites
- Java 21+ (your environment currently has Java 25)
- Maven
- OpenAI key (env var or `~/.codex/auth.json`)

### Step A: Configure keys and model

```bash
export OPENAI_API_KEY=your_key
export OPENAI_MODEL=gpt-4o-mini
```

If `OPENAI_API_KEY` is missing, app auto-reads:

- `~/.codex/auth.json` → `OPENAI_API_KEY`

### Step B: Choose retrieval store

```bash
export RAG_VECTOR_STORE=in-memory
```

or

```bash
export RAG_VECTOR_STORE=oracle
```

### Step C (Oracle only): DB config + schema

```bash
export ORACLE_JDBC_URL='jdbc:oracle:thin:@localhost:1521/FREEPDB1'
export ORACLE_JDBC_USER=system
export ORACLE_JDBC_PASSWORD=oracle
```

```bash
sqlplus system/oracle@localhost:1521/FREEPDB1 @src/main/resources/db/oracle-vector-schema.sql
```

### Step D: Build and run

```bash
cd /Users/atkumkum/Downloads/projects/04-spring-ai/spring-ai-rag-web-demo
mvn -DskipTests compile
mvn spring-boot:run
```

If port 8087 is already in use, either stop the old process or run with another port:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8091
```

---

## 4) Web UI Walkthrough (What each section does)

Open:

```bash
open http://localhost:8087/
```

Vector DB console page:

```bash
open http://localhost:8087/vector-db-console.html
```

### Section 1: Upload & Ingest
- Upload `.txt/.md` style content files
- Optional title/category metadata
- Ingests chunks into active store
- API used: `POST /api/rag/documents/upload`

### Section 2: RAG Properties
- Edit and save live properties:
  - `store`, `chunkSize`, `chunkOverlap`, `topK`, `rerankAlpha`, `queryExpansion`, `includeCitations`
- APIs used:
  - `GET /api/rag/properties`
  - `PUT /api/rag/properties`

### Section 3: Query Documents
- Ask a question
- Select one/many sources (or none = all)
- Optional category filter
- API used: `POST /api/rag/ask`

### Section 4: Evaluate
- Provide expected answer + relevant sources
- Returns retrieval/generation quality metrics
- API used: `POST /api/rag/evaluate`

### Separate page: Vector DB Console
- Page: `src/main/resources/static/vector-db-console.html`
- Purpose: query the **stored chunks directly** in active vector backend after ingestion.
- Supports:
  - document list refresh
  - metadata category filter
  - selected source filtering
  - topK retrieval control
  - sample one-click queries for quick onboarding
- API used: `POST /api/rag/retrieve`

#### SQL table query section (inside Vector DB Console)
- Includes a read-only SQL runner for table `RAG_CHUNKS`.
- API used: `POST /api/rag/sql`
- Safety constraints:
  - only single `SELECT` statements
  - blocks `INSERT/UPDATE/DELETE/MERGE/DDL`, comments, and semicolon-chained SQL
  - restricted to `FROM RAG_CHUNKS`

Sample SQL provided in UI:
- `SELECT id, source, title, category FROM rag_chunks`
- `SELECT source, COUNT(*) AS chunk_count FROM rag_chunks GROUP BY source ORDER BY chunk_count DESC`
- `SELECT category, COUNT(*) AS cnt FROM rag_chunks GROUP BY category ORDER BY cnt DESC`
- `SELECT id, source, SUBSTR(content,1,160) AS snippet FROM rag_chunks`
- `SELECT * FROM rag_chunks WHERE source = 'rag-basics.md'`

---

## 5) API Reference (with purpose)

### Health
`GET /api/rag/health`

Shows status + active store.

### List documents
`GET /api/rag/documents`

Returns uploaded + seeded docs with chunk counts.

### Upload & ingest
`POST /api/rag/documents/upload` (multipart)

Params: `file`, optional `title`, optional `category`.

### Get properties
`GET /api/rag/properties`

Returns current in-memory runtime RAG settings.

### Update properties
`PUT /api/rag/properties`

Updates runtime behavior immediately (including store selection).

### Ask
`POST /api/rag/ask`

Request fields:
- `question`
- `topK`
- `metadataFilters`
- `selectedSources` (one/all docs support)

### Evaluate
`POST /api/rag/evaluate`

Request fields:
- `question`
- `expectedAnswer`
- `relevantSources`
- `topK`
- `selectedSources`

Returns `EvalResponse` with `AskResponse` + metrics map.

### Retrieve (raw vector search)
`POST /api/rag/retrieve`

Request fields:
- `query`
- `topK`
- `metadataFilters`
- `selectedSources`

Returns a list of retrieved chunk views (`id/source/title/snippet/score/metadata`) without LLM generation.

### SQL (read-only table query)
`POST /api/rag/sql`

Request:
- `sql`: read-only select statement (must target `rag_chunks`)
- `limit`: max rows (capped server-side)

Response:
- `success`
- `message`
- `columns`
- `rows`

---

## 6) End-to-End Internal Flow (How each step is done)

1. **Ingestion**
   - Controller accepts upload
   - `RagPipelineService.ingestDocument(...)` chunks and writes to `RetrievalStore`
   - Tracks metadata in document registry

2. **Retrieval**
   - Query transformed (rewrite + optional expansion)
   - Candidate chunks fetched from active store
   - Optional source/category filtering applied

3. **Reranking**
   - `Reranker` combines base score + lexical bonus via alpha

4. **Context assembly**
   - Top-K chunks assembled as prompt context

5. **Generation**
   - Spring AI `ChatClient` calls OpenAI model
   - System prompt forces grounded behavior

6. **Citations + metrics**
   - Citation objects generated from selected chunks
   - Retrieval counters + hints are returned

7. **Evaluation**
   - Reuses ask pipeline
   - Computes Precision@K, Recall@K, MRR, faithfulness proxy

---

## 7) Known limitations / next improvements

- Oracle search currently has placeholder retrieval logic; plug in true vector SQL (`VECTOR_DISTANCE`) for production.
- Faithfulness currently uses lexical proxy; can be replaced with LLM-as-judge or RAGAS-style evaluation.
- UI is intentionally simple (single page). Can be upgraded to React/Vue with charts.

---

## 8) Handy commands

Compile:

```bash
mvn -DskipTests compile
```

Run on custom port:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8091
```

Health check:

```bash
curl http://localhost:8087/api/rag/health
```
