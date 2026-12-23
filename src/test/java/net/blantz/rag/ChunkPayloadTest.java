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

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.segment.TextSegment;
import io.qdrant.client.grpc.JsonWithInt.ListValue;
import io.qdrant.client.grpc.JsonWithInt.NullValue;
import io.qdrant.client.grpc.JsonWithInt.Struct;
import io.qdrant.client.grpc.JsonWithInt.Value;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChunkPayloadTest {

  private static Value str(String s) {
    return Value.newBuilder().setStringValue(s).build();
  }

  @Test
  void decodesTextAndTypedMetadata() {
    Map<String, Value> payload = new HashMap<>();
    payload.put(RagContract.TEXT_SEGMENT, str("chunk"));
    payload.put(RagContract.SOURCE, str("wiki"));
    payload.put(RagContract.CHUNK_INDEX, Value.newBuilder().setIntegerValue(7).build());
    payload.put("weight", Value.newBuilder().setDoubleValue(0.5).build());
    payload.put("draft", Value.newBuilder().setBoolValue(true).build());
    payload.put("nothing", Value.newBuilder().setNullValue(NullValue.NULL_VALUE).build());
    payload.put(
        "tags",
        Value.newBuilder().setListValue(ListValue.newBuilder().addValues(str("a"))).build());
    payload.put("nested", Value.newBuilder().setStructValue(Struct.newBuilder()).build());

    TextSegment seg = ChunkPayload.toTextSegment(payload).orElseThrow();
    Metadata md = seg.metadata();

    assertThat(seg.text()).isEqualTo("chunk");
    assertThat(md.getString(RagContract.SOURCE)).isEqualTo("wiki");
    assertThat(md.getLong(RagContract.CHUNK_INDEX)).isEqualTo(7L);
    assertThat(md.getDouble("weight")).isEqualTo(0.5);
    assertThat(md.getString("draft")).isEqualTo("true");
    assertThat(md.containsKey("nothing")).isFalse();
    assertThat(md.containsKey("tags")).isFalse();
    assertThat(md.containsKey("nested")).isFalse();
    assertThat(md.containsKey(RagContract.TEXT_SEGMENT)).isFalse();
  }

  @Test
  void decodesTheOptionalSummaryAndKeywords() {
    Map<String, Value> payload = new HashMap<>();
    payload.put(RagContract.TEXT_SEGMENT, str("chunk"));
    payload.put(RagContract.SUMMARY, str("Dorma is an Atlantean."));
    payload.put(RagContract.KEYWORDS, str("Namor, Dorma, Atlantis"));

    Metadata md = ChunkPayload.toTextSegment(payload).orElseThrow().metadata();

    assertThat(md.getString(RagContract.SUMMARY)).isEqualTo("Dorma is an Atlantean.");
    assertThat(md.getString(RagContract.KEYWORDS)).isEqualTo("Namor, Dorma, Atlantis");
  }

  @Test
  void readsTheEmbeddingModelsNameWhenThePointSaysIt() {
    assertThat(ChunkPayload.model(Map.of(RagContract.MODEL, str(RagContract.EMBEDDING_MODEL))))
        .contains("all-MiniLM-L6-v2");
    assertThat(ChunkPayload.model(Map.of(RagContract.TEXT_SEGMENT, str("text")))).isEmpty();
    assertThat(ChunkPayload.model(Map.of(RagContract.MODEL, str(" ")))).isEmpty();
    assertThat(
            ChunkPayload.model(
                Map.of(RagContract.MODEL, Value.newBuilder().setIntegerValue(384).build())))
        .isEmpty();
  }

  @Test
  void emptyWithoutText() {
    assertThat(ChunkPayload.toTextSegment(Map.of(RagContract.SOURCE, str("x")))).isEmpty();
  }

  @Test
  void emptyWhenTextIsNotAFlatString() {
    Value struct =
        Value.newBuilder()
            .setStructValue(Struct.newBuilder().putFields("text", str("hello")))
            .build();
    Optional<TextSegment> seg =
        ChunkPayload.toTextSegment(Map.of(RagContract.TEXT_SEGMENT, struct));
    assertThat(seg).isEmpty();
  }
}
