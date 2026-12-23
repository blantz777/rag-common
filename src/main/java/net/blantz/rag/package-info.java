/**
 * The RAG contract shared by ingest-watcher (writes the Qdrant collection) and Ai-router (searches
 * it): payload keys and collection settings ({@link net.blantz.rag.RagContract}), the embedding
 * model and splitter ({@link net.blantz.rag.RagModels}), payload decoding ({@link
 * net.blantz.rag.ChunkPayload}), search ({@link net.blantz.rag.QdrantSearcher}) and the collection
 * check ({@link net.blantz.rag.CollectionCheck}).
 */
package net.blantz.rag;
