# rag-common

`net.blantz:rag-common` — the Qdrant RAG contract shared by **ingest-watcher** (writes the
collection) and **Ai-router** (searches it). Plain Java 27, no Spring.

| Class | What it holds |
|---|---|
| `RagContract` | Collection defaults (`documents_v4`, read through the alias `documents`; 384 dims, Cosine; `VERSION` model/dimension), chunking (2048 / 256 overlap) and payload keys (`text_segment`, `path`, `file`, `source`, `text_hash`, `chunk_index`, `doc_hash`, `ingested_at`, and the optional `summary` / `keywords`: one sentence and up to six comma-separated terms for the whole document, from Apple's on-device model, copied to every chunk; absent on most points — ingest-watcher#1; and the optional `published_at` / `link` of an RSS feed item or a dated HTML page (ingest-watcher's `DocumentParser.pageHeader`), an RFC 3339 UTC time with a datetime index (`DATETIME_INDEXED`) and the item's URL — ingest-watcher#2) |
| `RagModels` | Factories for the AllMiniLM-L6-v2 embedding model and the recursive document splitter |
| `ChunkPayload` | Decodes a Qdrant payload into a LangChain4j `TextSegment` (text from `text_segment`, other keys copied with their types) |
| `QdrantSearcher` | Embeds a text and searches a collection: `search(text, limit, minScore)` returns `ScoredSegment`s (payload, no vectors), `search(text, limit, minScore, sources)` only from those `source` values (empty: all), and `search(…, sources, publishedSince)` also only chunks whose `published_at` is at or after that time (`null`: no limit; undated chunks never match one; Ai-router#31); `topScore(text)` is a top-1 search without payload, `topScore(text, publishedSince)` the same among dated chunks |
| `CollectionCheck` | `mismatch(CollectionInfo, dimension)` — describes how a collection's vector settings differ from the contract, or `null` |
| `CollectionAlias` | The alias readers search (rag-common#1): `target(client, alias)`, `point(client, alias, collection, dimension)` (checks the vectors, then moves the alias in one atomic change), `collectionName(model, version)` (`documents_<model>_v<n>`) |

**Changing the embedding model** (rag-common#1). Readers search the alias `documents`
(`RagContract.DOCUMENTS_ALIAS`), which names the live collection (`documents_v4`); writers name the
collection they fill. A new model fills its own collection beside the live one; the retrieval golden
set (`evals/retrieval.py`) compares the two; when the new one wins the alias moves
(`cluster-build/ops/qdrant/alias.py point <collection>`), and the router embeds queries with the new
model. `RagContract.VERSION` is the model and its vector size (`all-MiniLM-L6-v2/384`): a new model
is a new version and a new collection. Only the mechanism exists so far; no second model has been
tried.

Points are written through LangChain4j's `QdrantEmbeddingStore`, which stores the chunk text as a
flat string under `text_segment` and each metadata entry as its own payload key.

## Dependencies

Exposed as `api`: `dev.langchain4j:langchain4j` 1.24.1 (for `DocumentSplitters`; it brings
`langchain4j-core`), `langchain4j-embeddings-all-minilm-l6-v2` 1.24.1-beta34 and `io.qdrant:client`
1.20.0 — the versions Ai-router resolves through the LangChain4j 1.24.1 BOM (the Qdrant client
is the one `langchain4j-qdrant` brings). Keep them in step with
both apps.

## Build

```bash
./gradlew check                # Spotless, PMD 7.29.0, tests, JaCoCo LINE+BRANCH >= 95%
```

Build it with its consumers through the composite build: `cd ~/git/ai/cluster-build &&
./check-all.sh rag-common` (rag-common, ingest-watcher, Ai-router — the apps get this source
directly). An app built on its own resolves `net.blantz:rag-common:1.0.1-SNAPSHOT` from the `ai` org's
Maven registry on Forgejo, where CI publishes it after a passing push to master (`./gradlew
publishLibraries` in cluster-build publishes by hand).

## Licence

This library is licensed under the GNU Lesser General Public License, version 3 or later (LGPL-3.0-or-later). See [COPYING.LESSER](COPYING.LESSER), which adds to the GNU General Public License in [COPYING](COPYING).
