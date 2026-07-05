# Retrieval Service

Document ingestion and semantic retrieval for RAG pipelines: sliding-window
chunking, pluggable embeddings and hand-rolled similarity scoring
(cosine + Maximal Marginal Relevance re-ranking).

## Architecture (Ports & Adapters / Hexagonal)

```
                       +-----------------------------------------------+
   HTTP (FastAPI)      |                 APPLICATION                   |     driven adapters
  +----------------+   |  +-----------------------------------------+  |   +-------------------+
  | /api/retrieval |   |  |  Use cases                              |  |   | HashingEmbedder   |
  | DTOs + mappers +---+->|  IngestDocument (chunk->embed->upsert)  +--+-->| OllamaEmbedder*   |
  | Problem Details|   |  |  QueryCollection (embed->top-k->MMR)    |  |   +-------------------+
  +----------------+   |  +-------------------+---------------------+  |   | InMemory          |
   inbound adapter     |                      |  ports (Protocols)  |  |   |  VectorStore      |
                       |                      |  EmbedderPort       +--+-->|  (linear cosine)  |
                       |                      |  VectorStorePort    |  |   +-------------------+
                       |  +-----------------------------------------+  |
                       |  |                DOMAIN                   |  |   * documented stub,
                       |  |  Document / Chunk                       |  |     needs a local
                       |  |  SlidingWindowChunker (policy)          |  |     Ollama server
                       |  |  cosine_similarity + mmr_rerank         |  |
                       |  +-----------------------------------------+  |
                       +-----------------------------------------------+
                            composition/ = the only wiring point
```

- **Domain** holds the algorithms: chunking policy, cosine similarity and MMR,
  all implemented by hand on plain `list[float]` — no numpy, no langchain.
- **Application** defines **ports as `typing.Protocol`** and composes the
  ingest/query pipelines.
- **Composition root** (`composition/app.py`) selects adapters from settings.

## Algorithms (implemented from scratch)

- **Cosine similarity** (`domain/scoring.py`): `cos(a, b) = (a . b) / (||a|| ||b||)`,
  O(d) per pair, zero-norm safe.
- **MMR re-ranking** (`domain/scoring.py`): greedy selection maximizing
  `lambda * sim(d, q) - (1 - lambda) * max_{s in S} sim(d, s)` — relevance minus
  redundancy. O(k * n * d) with the max-similarity-to-selected maintained
  incrementally. Tests prove it demotes near-duplicate chunks that plain
  cosine ranking would keep.
- **Sliding-window chunking** (`domain/chunking.py`): word windows of
  `chunk_size` with `overlap` shared words between consecutive chunks
  (invariant: `0 <= overlap < chunk_size`).
- **Vector search** (`adapters/outbound/memory_vector_store.py`): brute-force
  cosine scan, O(n * d + n log n) per query. Fine up to ~10^5 vectors; the
  documented upgrade path is pgvector (exact/IVFFlat) or an HNSW index —
  only the adapter changes, never the use cases.

## Patterns on display

| Pattern | Where |
|---|---|
| Ports & Adapters | `application/ports.py` + `adapters/` |
| Policy object | `SlidingWindowChunker` with validated invariants |
| MMR (Carbonell & Goldstein) | `domain/scoring.py`, formula in the docstring |
| Repository-style store | `VectorStorePort` + `InMemoryVectorStore` |
| DTO + explicit mappers | `adapters/inbound/dto.py` / `mappers.py` |
| Problem Details (RFC 9457) | `adapters/inbound/problems.py` |

## API

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/retrieval/collections/{cid}/documents` | Ingest. Body: `{"text": "...", "documentId": "optional"}` |
| `POST` | `/api/retrieval/collections/{cid}/query` | Query. Body: `{"text": "...", "k": 5, "useMmr": false, "mmrLambda": 0.5}` |
| `GET` | `/health` | Liveness probe |

## Run it

```bash
pip install -e .[dev]
uvicorn retrieval.main:app --port 8001
# or: python -m retrieval.main
```

```bash
curl -s -X POST localhost:8001/api/retrieval/collections/kb/documents \
  -H "Content-Type: application/json" \
  -d '{"text": "python is a programming language"}'

curl -s -X POST localhost:8001/api/retrieval/collections/kb/query \
  -H "Content-Type: application/json" \
  -d '{"text": "programming", "k": 3, "useMmr": true}'
```

### Swap adapters via environment (prefix `RETRIEVAL_`)

| Variable | Values (default first) | Effect |
|---|---|---|
| `RETRIEVAL_EMBEDDER` | `hashing` \| `ollama` | Hashing is deterministic (dev/tests); Ollama gives real semantic vectors |
| `RETRIEVAL_EMBEDDING_DIM` | `256` | Hashing embedder dimension |
| `RETRIEVAL_OLLAMA_URL` / `RETRIEVAL_OLLAMA_EMBED_MODEL` | `http://localhost:11434` / `nomic-embed-text` | Ollama embedder settings |
| `RETRIEVAL_CHUNK_SIZE` / `RETRIEVAL_CHUNK_OVERLAP` | `128` / `32` | Chunking policy (words) |

The default `HashingEmbedder` uses the hashing trick (SHA-256 word buckets +
L2 normalization): deterministic across processes, zero external dependencies,
ideal for tests and demos. Do not mix embedders within a collection.

### Tests

```bash
pytest
```

Tests never require Docker or external services: the hashing embedder and the
in-memory vector store make the whole stack run in-process.

### Docker

```bash
docker build -t aislate/retrieval-service .
docker run -p 8001:8001 aislate/retrieval-service
```
