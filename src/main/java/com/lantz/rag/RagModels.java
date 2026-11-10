package com.lantz.rag;

import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.model.embedding.onnx.allminilml6v2.AllMiniLmL6V2EmbeddingModel;

/**
 * Builds the embedding model and document splitter both sides of the contract must agree on. A
 * collection embedded with one model and searched with another returns noise, so neither app
 * constructs these directly.
 */
public final class RagModels {

  private RagModels() {}

  /**
   * Creates the AllMiniLM-L6-v2 ONNX embedding model ({@value RagContract#DIMENSION} dimensions).
   * Loading it takes about a second, so callers should build one and share it.
   *
   * @return a new embedding model
   */
  public static AllMiniLmL6V2EmbeddingModel embeddingModel() {
    return new AllMiniLmL6V2EmbeddingModel();
  }

  /**
   * Creates the recursive splitter ({@value RagContract#CHUNK_SIZE} characters, {@value
   * RagContract#CHUNK_OVERLAP} overlap) documents are chunked with before embedding.
   *
   * @return a new document splitter
   */
  public static DocumentSplitter documentSplitter() {
    return DocumentSplitters.recursive(RagContract.CHUNK_SIZE, RagContract.CHUNK_OVERLAP);
  }
}
