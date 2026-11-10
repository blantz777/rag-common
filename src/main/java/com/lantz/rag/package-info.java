/**
 * The RAG contract shared by ingest-watcher (writes the Qdrant collection) and Ai-router (searches
 * it): payload keys and collection settings ({@link com.lantz.rag.RagContract}), the embedding
 * model and splitter ({@link com.lantz.rag.RagModels}), payload decoding ({@link
 * com.lantz.rag.ChunkPayload}), search ({@link com.lantz.rag.QdrantSearcher}) and the collection
 * check ({@link com.lantz.rag.CollectionCheck}).
 */
package com.lantz.rag;
