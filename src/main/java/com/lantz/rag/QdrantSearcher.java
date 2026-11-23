package com.lantz.rag;

import dev.langchain4j.model.embedding.EmbeddingModel;
import io.qdrant.client.ConditionFactory;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.grpc.Common.Filter;
import io.qdrant.client.grpc.Points.ScoredPoint;
import io.qdrant.client.grpc.Points.SearchPoints;
import io.qdrant.client.grpc.Points.WithPayloadSelector;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ExecutionException;

/**
 * Embeds a text and searches a collection over the gRPC client, reading Qdrant's own scores and the
 * payload only (no vectors are returned).
 */
public final class QdrantSearcher {

  private final QdrantClient client;
  private final String collection;
  private final EmbeddingModel embeddingModel;

  /**
   * Creates the searcher.
   *
   * @param client the Qdrant client
   * @param collection the collection to search
   * @param embeddingModel the model the collection was embedded with
   */
  public QdrantSearcher(
      final QdrantClient client, final String collection, final EmbeddingModel embeddingModel) {
    this.client = client;
    this.collection = collection;
    this.embeddingModel = embeddingModel;
  }

  /**
   * Returns the closest chunks with their payload decoded by {@link ChunkPayload}, best first.
   * Points without flat-string text are skipped.
   *
   * @param text the text to search with
   * @param limit maximum number of points to fetch
   * @param minScore Qdrant score threshold
   * @return the decoded hits, in Qdrant's order
   * @throws InterruptedException if interrupted while waiting for Qdrant
   * @throws ExecutionException if the search fails
   */
  public List<ScoredSegment> search(final String text, final int limit, final float minScore)
      throws InterruptedException, ExecutionException {
    return search(text, limit, minScore, List.of());
  }

  /**
   * Like {@link #search(String, int, float)}, limited to chunks whose {@link RagContract#SOURCE} is
   * one of {@code sources} (the {@code source} keyword index); an empty collection searches every
   * source.
   *
   * @param text the text to search with
   * @param limit maximum number of points to fetch
   * @param minScore Qdrant score threshold
   * @param sources the sources to search, or empty for all
   * @return the decoded hits, in Qdrant's order
   * @throws InterruptedException if interrupted while waiting for Qdrant
   * @throws ExecutionException if the search fails
   */
  public List<ScoredSegment> search(
      final String text, final int limit, final float minScore, final Collection<String> sources)
      throws InterruptedException, ExecutionException {
    final SearchPoints.Builder builder =
        request(text, limit)
            .setScoreThreshold(minScore)
            .setWithPayload(WithPayloadSelector.newBuilder().setEnable(true).build());
    if (!sources.isEmpty()) {
      builder.setFilter(
          Filter.newBuilder()
              .addMust(ConditionFactory.matchKeywords(RagContract.SOURCE, List.copyOf(sources)))
              .build());
    }
    final SearchPoints request = builder.build();
    final List<ScoredSegment> hits = new ArrayList<>();
    for (final ScoredPoint point : client.searchAsync(request).get()) {
      ChunkPayload.toTextSegment(point.getPayloadMap())
          .ifPresent(segment -> hits.add(new ScoredSegment(point.getScore(), segment)));
    }
    return hits;
  }

  /**
   * Returns the score of the single closest point, without payload or score threshold.
   *
   * @param text the text to search with
   * @return the best score, or {@code 0} when the collection is empty
   * @throws InterruptedException if interrupted while waiting for Qdrant
   * @throws ExecutionException if the search fails
   */
  public double topScore(final String text) throws InterruptedException, ExecutionException {
    final List<ScoredPoint> points = client.searchAsync(request(text, 1).build()).get();
    return points.isEmpty() ? 0 : points.get(0).getScore();
  }

  private SearchPoints.Builder request(final String text, final int limit) {
    final float[] vector = embeddingModel.embed(text).content().vector();
    final List<Float> vectorList = new ArrayList<>(vector.length);
    for (final float v : vector) {
      vectorList.add(v);
    }
    return SearchPoints.newBuilder()
        .setCollectionName(collection)
        .addAllVector(vectorList)
        .setLimit(limit);
  }
}
