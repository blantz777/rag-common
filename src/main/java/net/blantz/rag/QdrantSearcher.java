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

import com.google.protobuf.Timestamp;
import dev.langchain4j.model.embedding.EmbeddingModel;
import io.qdrant.client.ConditionFactory;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.grpc.Common.DatetimeRange;
import io.qdrant.client.grpc.Common.Filter;
import io.qdrant.client.grpc.Points.ScoredPoint;
import io.qdrant.client.grpc.Points.SearchPoints;
import io.qdrant.client.grpc.Points.WithPayloadSelector;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ExecutionException;
import org.jspecify.annotations.Nullable;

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
    return search(text, limit, minScore, sources, null);
  }

  /**
   * Like {@link #search(String, int, float, Collection)}, also limited to chunks whose {@link
   * RagContract#PUBLISHED_AT} is at or after {@code publishedSince} (its datetime index): feed
   * items and dated pages. Chunks without a publish time never match a date limit.
   *
   * @param text the text to search with
   * @param limit maximum number of points to fetch
   * @param minScore Qdrant score threshold
   * @param sources the sources to search, or empty for all
   * @param publishedSince the earliest publish time, or {@code null} for no date limit
   * @return the decoded hits, in Qdrant's order
   * @throws InterruptedException if interrupted while waiting for Qdrant
   * @throws ExecutionException if the search fails
   */
  public List<ScoredSegment> search(
      final String text,
      final int limit,
      final float minScore,
      final Collection<String> sources,
      final @Nullable Instant publishedSince)
      throws InterruptedException, ExecutionException {
    final SearchPoints.Builder builder =
        request(text, limit)
            .setScoreThreshold(minScore)
            .setWithPayload(WithPayloadSelector.newBuilder().setEnable(true).build());
    final Filter filter = filter(sources, publishedSince);
    if (filter != null) builder.setFilter(filter);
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
    return topScore(text, null);
  }

  /**
   * Like {@link #topScore(String)}, among the chunks published at or after {@code publishedSince}.
   *
   * @param text the text to search with
   * @param publishedSince the earliest publish time, or {@code null} for no date limit
   * @return the best score, or {@code 0} when nothing matches
   * @throws InterruptedException if interrupted while waiting for Qdrant
   * @throws ExecutionException if the search fails
   */
  public double topScore(final String text, final @Nullable Instant publishedSince)
      throws InterruptedException, ExecutionException {
    final SearchPoints.Builder builder = request(text, 1);
    final Filter filter = filter(List.of(), publishedSince);
    if (filter != null) builder.setFilter(filter);
    final List<ScoredPoint> points = client.searchAsync(builder.build()).get();
    return points.isEmpty() ? 0 : points.get(0).getScore();
  }

  /** The source and date conditions, or {@code null} when there are none. */
  static @Nullable Filter filter(
      final Collection<String> sources, final @Nullable Instant publishedSince) {
    final Filter.Builder filter = Filter.newBuilder();
    if (!sources.isEmpty()) {
      filter.addMust(ConditionFactory.matchKeywords(RagContract.SOURCE, List.copyOf(sources)));
    }
    if (publishedSince != null) {
      filter.addMust(
          ConditionFactory.datetimeRange(
              RagContract.PUBLISHED_AT,
              DatetimeRange.newBuilder()
                  .setGte(
                      Timestamp.newBuilder()
                          .setSeconds(publishedSince.getEpochSecond())
                          .setNanos(publishedSince.getNano()))
                  .build()));
    }
    return filter.getMustCount() == 0 ? null : filter.build();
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
