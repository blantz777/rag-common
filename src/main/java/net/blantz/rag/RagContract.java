/*
 * Copyright (C) 2026 Brian Lantz
 *
 * This library is free software: you can redistribute it and/or modify it under
 * the terms of the GNU Lesser General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option) any
 * later version.
 *
 * This library is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public License for more
 * details.
 *
 * You should have received a copy of the GNU Lesser General Public License along
 * with this library. If not, see <https://www.gnu.org/licenses/>.
 */
package net.blantz.rag;

import io.qdrant.client.grpc.Collections.Distance;
import java.util.List;

/**
 * The Qdrant contract shared by ingest-watcher (writer) and Ai-router (reader): collection
 * settings, chunking parameters and payload keys.
 *
 * <p>Points are written through LangChain4j's {@code QdrantEmbeddingStore}, which stores the chunk
 * text as a flat string under {@link #TEXT_SEGMENT} and every metadata entry as its own top-level
 * payload key.
 */
@SuppressWarnings("PMD.DataClass") // a constants holder, not a data class
public final class RagContract {

  /**
   * Default collection name: the collection ingest-watcher fills. Since 2026-12-16 {@code
   * documents_v4}: each chunk embedded after its document's title (cluster-build#18), and every
   * file chunked again after the chunker fix (ingest-watcher#8). {@code documents_v3}, with the old
   * chunks, is kept for rollback.
   */
  public static final String DEFAULT_COLLECTION = "documents_v4";

  /**
   * The alias readers search (rag-common#1, {@link CollectionAlias}): it names the live collection,
   * {@link #DEFAULT_COLLECTION} today, so a collection filled with a new embedding model can take
   * over by moving it.
   */
  public static final String DOCUMENTS_ALIAS = "documents";

  /** The embedding model the collection is filled with. */
  public static final String EMBEDDING_MODEL = "all-MiniLM-L6-v2";

  /** Vector size of the embedding model (AllMiniLM-L6-v2). */
  public static final int DIMENSION = 384;

  /**
   * The contract's version: the embedding model and its vector size, which a reader's and a
   * writer's must match. A new model is a new version and a new collection ({@link
   * CollectionAlias#collectionName}).
   */
  public static final String VERSION = EMBEDDING_MODEL + "/" + DIMENSION;

  /** Vector distance the collection must use. */
  public static final Distance DISTANCE = Distance.Cosine;

  /** Maximum chunk size, in characters, of the recursive document splitter. */
  public static final int CHUNK_SIZE = 2048;

  /** Overlap, in characters, between consecutive chunks. */
  public static final int CHUNK_OVERLAP = 256;

  /** Payload key holding the chunk text (a flat string). */
  public static final String TEXT_SEGMENT = "text_segment";

  /** Payload key holding the document's path relative to the staging root. */
  public static final String PATH = "path";

  /** Payload key holding the document's file name. */
  public static final String FILE = "file";

  /** Payload key holding the source (top-level staging directory). */
  public static final String SOURCE = "source";

  /** Payload key holding the SHA-256 of the chunk text. */
  public static final String TEXT_HASH = "text_hash";

  /** Payload key holding the chunk's position in its document (an integer). */
  public static final String CHUNK_INDEX = "chunk_index";

  /** Payload key holding the hash of the whole document. */
  public static final String DOC_HASH = "doc_hash";

  /** Payload key holding the ISO-8601 ingest timestamp. */
  public static final String INGESTED_AT = "ingested_at";

  /**
   * Optional payload key holding a one-sentence summary of the whole document (a flat string),
   * written by Apple's on-device model at ingest time and copied to every chunk of the document.
   * Absent when the writer is off, skipped the source, or the model gave nothing
   * (ingest-watcher#1).
   */
  public static final String SUMMARY = "summary";

  /**
   * Optional payload key holding up to six proper names and key terms of the whole document,
   * comma-separated in one flat string (LangChain4j metadata has no list values). Written with
   * {@link #SUMMARY}, under the same conditions.
   */
  public static final String KEYWORDS = "keywords";

  /**
   * Optional payload key holding when a feed item was published, as an RFC 3339 UTC timestamp
   * ({@code 2026-11-22T13:05:00Z}); the item's first-seen time when the feed gives none. Only RSS
   * item documents carry it (ingest-watcher#2). It has a datetime index, so a reader can filter on
   * it ("published since yesterday").
   */
  public static final String PUBLISHED_AT = "published_at";

  /**
   * Optional payload key holding a feed item's link (its article URL), with {@link #PUBLISHED_AT}.
   */
  public static final String LINK = "link";

  /**
   * Payload key holding the name of the embedding model the point's vector was made with ({@link
   * #EMBEDDING_MODEL} for this contract; rag-common#3). A vector says nothing about where it came
   * from, and two models can share a size: with the name on every point, a collection that holds
   * vectors of more than one model can be found by counting, and a point written by a writer on
   * another model stands out. Points written before 2026-12-23 got it from {@code
   * cluster-build/ops/qdrant/model.py backfill}.
   */
  public static final String MODEL = "embedding_model";

  /** Payload keys that carry a keyword index (delete-by-path, source delete and filter). */
  public static final List<String> KEYWORD_INDEXED = List.of(PATH, TEXT_HASH, SOURCE);

  /** Payload keys that carry a datetime index (range filters on RFC 3339 timestamps). */
  public static final List<String> DATETIME_INDEXED = List.of(PUBLISHED_AT);

  private RagContract() {}
}
