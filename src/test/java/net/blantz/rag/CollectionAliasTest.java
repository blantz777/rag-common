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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.common.util.concurrent.Futures;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.grpc.Collections.AliasDescription;
import io.qdrant.client.grpc.Collections.AliasOperations;
import io.qdrant.client.grpc.Collections.CollectionConfig;
import io.qdrant.client.grpc.Collections.CollectionInfo;
import io.qdrant.client.grpc.Collections.CollectionOperationResponse;
import io.qdrant.client.grpc.Collections.CollectionParams;
import io.qdrant.client.grpc.Collections.VectorParams;
import io.qdrant.client.grpc.Collections.VectorsConfig;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CollectionAliasTest {

  private final QdrantClient client = mock(QdrantClient.class);

  private static CollectionInfo info(int size) {
    return CollectionInfo.newBuilder()
        .setConfig(
            CollectionConfig.newBuilder()
                .setParams(
                    CollectionParams.newBuilder()
                        .setVectorsConfig(
                            VectorsConfig.newBuilder()
                                .setParams(
                                    VectorParams.newBuilder()
                                        .setSize(size)
                                        .setDistance(RagContract.DISTANCE)))))
        .build();
  }

  private void aliases(AliasDescription... found) {
    when(client.listAliasesAsync()).thenReturn(Futures.immediateFuture(List.of(found)));
  }

  private static AliasDescription alias(String name, String collection) {
    return AliasDescription.newBuilder().setAliasName(name).setCollectionName(collection).build();
  }

  @Test
  void targetFindsTheAliasOrNothing() throws Exception {
    aliases(alias("other", "x"), alias("documents", "documents_v2"));
    assertThat(CollectionAlias.target(client, "documents")).contains("documents_v2");
    assertThat(CollectionAlias.target(client, "missing")).isEmpty();
  }

  @Test
  void pointMovesAnExistingAliasInOneChange() throws Exception {
    aliases(alias("documents", "documents_v2"));
    when(client.getCollectionInfoAsync("documents_bge_v1"))
        .thenReturn(Futures.immediateFuture(info(384)));
    when(client.updateAliasesAsync(anyList()))
        .thenReturn(Futures.immediateFuture(CollectionOperationResponse.getDefaultInstance()));

    Optional<String> before = CollectionAlias.point(client, "documents", "documents_bge_v1", 384);

    assertThat(before).contains("documents_v2");
    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<AliasOperations>> ops = ArgumentCaptor.forClass(List.class);
    verify(client).updateAliasesAsync(ops.capture());
    assertThat(ops.getValue()).hasSize(2);
    assertThat(ops.getValue().get(0).getDeleteAlias().getAliasName()).isEqualTo("documents");
    assertThat(ops.getValue().get(1).getCreateAlias().getCollectionName())
        .isEqualTo("documents_bge_v1");
  }

  @Test
  void pointCreatesANewAliasAndRefusesAMismatchedCollection() throws Exception {
    aliases();
    when(client.getCollectionInfoAsync("documents_v2"))
        .thenReturn(Futures.immediateFuture(info(384)));
    when(client.getCollectionInfoAsync("wrong")).thenReturn(Futures.immediateFuture(info(768)));
    when(client.updateAliasesAsync(anyList()))
        .thenReturn(Futures.immediateFuture(CollectionOperationResponse.getDefaultInstance()));

    assertThat(CollectionAlias.point(client, "documents", "documents_v2", 384)).isEmpty();
    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<AliasOperations>> ops = ArgumentCaptor.forClass(List.class);
    verify(client).updateAliasesAsync(ops.capture());
    assertThat(ops.getValue()).hasSize(1);
    assertThat(ops.getValue().get(0).hasDeleteAlias()).isFalse();
    assertThat(ops.getValue().get(0).getCreateAlias().getCollectionName())
        .isEqualTo("documents_v2");
    assertThatThrownBy(() -> CollectionAlias.point(client, "documents", "wrong", 384))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("vector size 768");
    verify(client, never()).getCollectionInfoAsync("documents");
  }

  @Test
  void collectionNamesCarryTheModel() {
    assertThat(CollectionAlias.collectionName("all-MiniLM-L6-v2", 1))
        .isEqualTo("documents_all_minilm_l6_v2_v1");
    assertThat(CollectionAlias.collectionName("BAAI/bge-small-en-v1.5", 2))
        .isEqualTo("documents_baai_bge_small_en_v1_5_v2");
    assertThatThrownBy(() -> CollectionAlias.collectionName("--", 1))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> CollectionAlias.collectionName("m", 0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(RagContract.VERSION).isEqualTo("all-MiniLM-L6-v2/384");
  }
}
