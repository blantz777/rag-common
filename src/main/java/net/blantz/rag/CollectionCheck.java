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

import io.qdrant.client.grpc.Collections.CollectionInfo;
import io.qdrant.client.grpc.Collections.VectorParams;
import io.qdrant.client.grpc.Collections.VectorsConfig;
import org.jspecify.annotations.Nullable;

/**
 * Checks that a collection's vector settings match the embedding model: one unnamed vector of the
 * model's size with {@link RagContract#DISTANCE}. A mismatch makes every search silently return
 * nothing or noise.
 */
public final class CollectionCheck {

  private CollectionCheck() {}

  /**
   * Describes how the collection's vector settings differ from what the contract expects.
   *
   * @param info the collection's info
   * @param dimension the embedding model's vector size
   * @return the problem, or {@code null} when the collection matches
   */
  @SuppressWarnings("PMD.OnlyOneReturn") // guard clauses read clearer than one exit here
  public static @Nullable String mismatch(final CollectionInfo info, final int dimension) {
    final VectorsConfig vectors = info.getConfig().getParams().getVectorsConfig();
    if (!vectors.hasParams()) {
      return "it uses named vectors; the router expects one unnamed vector";
    }
    final VectorParams params = vectors.getParams();
    if (params.getSize() != dimension) {
      return "vector size " + params.getSize() + ", embedding model produces " + dimension;
    }
    if (params.getDistance() != RagContract.DISTANCE) {
      return "distance " + params.getDistance() + ", expected " + RagContract.DISTANCE;
    }
    return null;
  }
}
