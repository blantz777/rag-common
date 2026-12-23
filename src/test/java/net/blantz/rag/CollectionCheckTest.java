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

import io.qdrant.client.grpc.Collections.CollectionConfig;
import io.qdrant.client.grpc.Collections.CollectionInfo;
import io.qdrant.client.grpc.Collections.CollectionParams;
import io.qdrant.client.grpc.Collections.Distance;
import io.qdrant.client.grpc.Collections.VectorParams;
import io.qdrant.client.grpc.Collections.VectorParamsMap;
import io.qdrant.client.grpc.Collections.VectorsConfig;
import org.junit.jupiter.api.Test;

class CollectionCheckTest {

  private static CollectionInfo info(VectorsConfig vectors) {
    return CollectionInfo.newBuilder()
        .setConfig(
            CollectionConfig.newBuilder()
                .setParams(CollectionParams.newBuilder().setVectorsConfig(vectors)))
        .build();
  }

  private static CollectionInfo unnamed(long size, Distance distance) {
    return info(
        VectorsConfig.newBuilder()
            .setParams(VectorParams.newBuilder().setSize(size).setDistance(distance))
            .build());
  }

  @Test
  void matches() {
    assertThat(CollectionCheck.mismatch(unnamed(384, Distance.Cosine), 384)).isNull();
  }

  @Test
  void namedVectors() {
    CollectionInfo named =
        info(
            VectorsConfig.newBuilder()
                .setParamsMap(
                    VectorParamsMap.newBuilder()
                        .putMap(
                            "dense",
                            VectorParams.newBuilder()
                                .setSize(384)
                                .setDistance(Distance.Cosine)
                                .build()))
                .build());
    assertThat(CollectionCheck.mismatch(named, 384)).contains("named vectors");
  }

  @Test
  void wrongSize() {
    assertThat(CollectionCheck.mismatch(unnamed(768, Distance.Cosine), 384))
        .isEqualTo("vector size 768, embedding model produces 384");
  }

  @Test
  void wrongDistance() {
    assertThat(CollectionCheck.mismatch(unnamed(384, Distance.Dot), 384))
        .isEqualTo("distance Dot, expected Cosine");
  }
}
