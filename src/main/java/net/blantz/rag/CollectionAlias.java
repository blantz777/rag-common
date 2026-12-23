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

import io.qdrant.client.QdrantClient;
import io.qdrant.client.grpc.Collections.AliasDescription;
import io.qdrant.client.grpc.Collections.AliasOperations;
import io.qdrant.client.grpc.Collections.CreateAlias;
import io.qdrant.client.grpc.Collections.DeleteAlias;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

/**
 * The alias readers search (rag-common#1): {@link RagContract#DOCUMENTS_ALIAS} names the live
 * collection, so a new embedding model can fill a collection of its own beside it, be compared (the
 * retrieval golden set, Ai-router#13) and take over by moving the alias, with no reader restarted
 * and no time without RAG. Writers name the collection they fill, never the alias.
 *
 * <p>A collection for a model is named {@link #collectionName}: {@code documents_<model>_v<n>}.
 */
public final class CollectionAlias {

  private CollectionAlias() {}

  /**
   * The collection an alias points at.
   *
   * @param client the Qdrant client
   * @param alias the alias
   * @return the collection, or empty when there is no such alias
   * @throws InterruptedException if interrupted while waiting for Qdrant
   * @throws ExecutionException if the call fails
   */
  public static Optional<String> target(final QdrantClient client, final String alias)
      throws InterruptedException, ExecutionException {
    return client.listAliasesAsync().get().stream()
        .filter(a -> a.getAliasName().equals(alias))
        .map(AliasDescription::getCollectionName)
        .findFirst();
  }

  /**
   * Points an alias at a collection in one atomic change (the old alias deleted and the new one
   * created together, so a reader never sees neither), after checking the collection matches the
   * embedding model's vectors ({@link CollectionCheck}).
   *
   * @param client the Qdrant client
   * @param alias the alias
   * @param collection the collection it should name
   * @param dimension the vector size of the model the collection was filled with
   * @return the collection the alias named before, or empty when it was new
   * @throws IllegalStateException when the collection doesn't match the model
   * @throws InterruptedException if interrupted while waiting for Qdrant
   * @throws ExecutionException if a call fails (no such collection, among others)
   */
  public static Optional<String> point(
      final QdrantClient client, final String alias, final String collection, final int dimension)
      throws InterruptedException, ExecutionException {
    final String problem =
        CollectionCheck.mismatch(client.getCollectionInfoAsync(collection).get(), dimension);
    if (problem != null) {
      throw new IllegalStateException(
          "Not moving '" + alias + "' to '" + collection + "': " + problem);
    }
    final Optional<String> before = target(client, alias);
    final List<AliasOperations> ops = new ArrayList<>();
    if (before.isPresent()) {
      ops.add(
          AliasOperations.newBuilder()
              .setDeleteAlias(DeleteAlias.newBuilder().setAliasName(alias))
              .build());
    }
    ops.add(
        AliasOperations.newBuilder()
            .setCreateAlias(
                CreateAlias.newBuilder().setAliasName(alias).setCollectionName(collection))
            .build());
    client.updateAliasesAsync(ops).get();
    return before;
  }

  /**
   * The collection name for an embedding model: {@code documents_<model>_v<version>}, the model's
   * name lower-cased with every run of other characters as one {@code _}.
   *
   * @param model the embedding model ({@code all-MiniLM-L6-v2}, {@code bge-small-en-v1.5})
   * @param version the collection's version for that model, from 1
   * @return the name
   */
  public static String collectionName(final String model, final int version) {
    final String slug =
        model.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
    if (slug.isEmpty() || version < 1) {
      throw new IllegalArgumentException("a model name and a version from 1 are needed");
    }
    return "documents_" + slug + "_v" + version;
  }
}
