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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.common.util.concurrent.Futures;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.grpc.JsonWithInt.Value;
import io.qdrant.client.grpc.Points.ScoredPoint;
import io.qdrant.client.grpc.Points.SearchPoints;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class QdrantSearcherTest {

  private final QdrantClient client = mock(QdrantClient.class);
  private final EmbeddingModel model = mock(EmbeddingModel.class);
  private final QdrantSearcher searcher = new QdrantSearcher(client, "documents_v2", model);

  @BeforeEach
  void stubEmbedding() {
    when(model.embed("query"))
        .thenReturn(Response.from(Embedding.from(new float[] {0.1f, 0.2f, 0.3f})));
  }

  private void stubSearch(List<ScoredPoint> points) {
    when(client.searchAsync(any(SearchPoints.class))).thenReturn(Futures.immediateFuture(points));
  }

  private SearchPoints captured() {
    ArgumentCaptor<SearchPoints> req = ArgumentCaptor.forClass(SearchPoints.class);
    verify(client).searchAsync(req.capture());
    return req.getValue();
  }

  private static ScoredPoint point(float score, String text) {
    ScoredPoint.Builder b = ScoredPoint.newBuilder().setScore(score);
    if (text != null) {
      b.putPayload(RagContract.TEXT_SEGMENT, Value.newBuilder().setStringValue(text).build());
    }
    return b.build();
  }

  @Test
  void searchDecodesHitsAndSkipsPointsWithoutText() throws Exception {
    stubSearch(List.of(point(0.9f, "first"), point(0.8f, null), point(0.7f, "second")));

    List<ScoredSegment> hits = searcher.search("query", 5, 0.65f);

    assertThat(hits).extracting(h -> h.segment().text()).containsExactly("first", "second");
    assertThat(hits).extracting(ScoredSegment::score).containsExactly(0.9f, 0.7f);
    SearchPoints req = captured();
    assertThat(req.getCollectionName()).isEqualTo("documents_v2");
    assertThat(req.getLimit()).isEqualTo(5);
    assertThat(req.getScoreThreshold()).isEqualTo(0.65f);
    assertThat(req.getWithPayload().getEnable()).isTrue();
    assertThat(req.getVectorList()).containsExactly(0.1f, 0.2f, 0.3f);
  }

  @Test
  void searchWithSourcesFiltersOnTheSourceKeywordAndWithoutSearchesAll() throws Exception {
    stubSearch(List.of(point(0.9f, "first")));

    assertThat(searcher.search("query", 5, 0.4f, List.of("wookieepedia", "memory-alpha")))
        .hasSize(1);
    SearchPoints req = captured();
    assertThat(req.getFilter().getMustList()).hasSize(1);
    assertThat(req.getFilter().getMust(0).getField().getKey()).isEqualTo(RagContract.SOURCE);
    assertThat(req.getFilter().getMust(0).getField().getMatch().getKeywords().getStringsList())
        .containsExactly("wookieepedia", "memory-alpha");
  }

  @Test
  void searchWithoutSourcesHasNoFilter() throws Exception {
    stubSearch(List.of());
    assertThat(searcher.search("query", 5, 0.4f, List.of())).isEmpty();
    assertThat(captured().hasFilter()).isFalse();
  }

  @Test
  void topScoreSearchesTopOneWithoutPayloadOrThreshold() throws Exception {
    stubSearch(List.of(point(0.63f, null)));

    assertThat(searcher.topScore("query")).isEqualTo(0.63f);
    SearchPoints req = captured();
    assertThat(req.getLimit()).isEqualTo(1);
    assertThat(req.hasScoreThreshold()).isFalse();
    assertThat(req.hasWithPayload()).isFalse();
  }

  @Test
  void topScoreIsZeroForAnEmptyCollection() throws Exception {
    stubSearch(List.of());
    assertThat(searcher.topScore("query")).isZero();
  }

  @Test
  void aDateLimitAddsAPublishedAtRangeBesideTheSources() throws Exception {
    stubSearch(List.of(point(0.9f, "first")));
    Instant since = Instant.parse("2026-11-23T00:00:00Z");

    searcher.search("query", 5, 0.4f, List.of("infoq-java"), since);

    SearchPoints req = captured();
    assertThat(req.getFilter().getMustList()).hasSize(2);
    assertThat(req.getFilter().getMust(1).getField().getKey()).isEqualTo(RagContract.PUBLISHED_AT);
    assertThat(req.getFilter().getMust(1).getField().getDatetimeRange().getGte().getSeconds())
        .isEqualTo(since.getEpochSecond());
  }

  @Test
  void topScoreSinceFiltersOnlyOnTheDate() throws Exception {
    stubSearch(List.of(point(0.71f, null)));

    assertThat(searcher.topScore("query", Instant.parse("2026-11-29T00:00:00Z"))).isEqualTo(0.71f);
    SearchPoints req = captured();
    assertThat(req.getFilter().getMustList()).hasSize(1);
    assertThat(req.getFilter().getMust(0).getField().getKey()).isEqualTo(RagContract.PUBLISHED_AT);
  }
}
