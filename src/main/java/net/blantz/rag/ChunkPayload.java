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

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.segment.TextSegment;
import io.qdrant.client.grpc.JsonWithInt.Value;
import java.util.Map;
import java.util.Optional;

/** Decodes a Qdrant point payload written under {@link RagContract} back into a text segment. */
public final class ChunkPayload {

  private ChunkPayload() {}

  /**
   * Decodes a payload into a segment: the text from {@link RagContract#TEXT_SEGMENT}, every other
   * key copied into the metadata with its own type.
   *
   * @param payload the point's payload
   * @return the segment, or empty when the payload has no flat-string text
   */
  public static Optional<TextSegment> toTextSegment(final Map<String, Value> payload) {
    final Value text = payload.get(RagContract.TEXT_SEGMENT);
    Optional<TextSegment> segment = Optional.empty();
    if (text != null && text.hasStringValue()) {
      final Metadata metadata = new Metadata();
      payload.forEach(
          (key, value) -> {
            if (!RagContract.TEXT_SEGMENT.equals(key)) {
              putValue(metadata, key, value);
            }
          });
      segment = Optional.of(TextSegment.from(text.getStringValue(), metadata));
    }
    return segment;
  }

  /**
   * The embedding model a point's vector was made with ({@link RagContract#MODEL}).
   *
   * @param payload the point's payload
   * @return the model's name, or empty for a point that does not say
   */
  public static Optional<String> model(final Map<String, Value> payload) {
    final Value model = payload.get(RagContract.MODEL);
    // A value that is not a string reads as "", so it needs no check of its own.
    return model != null && !model.getStringValue().isBlank()
        ? Optional.of(model.getStringValue())
        : Optional.empty();
  }

  /**
   * Copies one payload value into the metadata with its own type. Reading every value as a string
   * turned the integer {@link RagContract#CHUNK_INDEX} into {@code ""}. Booleans are stored as
   * strings ({@link Metadata} has no boolean type); null, list and struct values are not part of
   * the contract and are skipped.
   *
   * @param metadata the metadata to add to
   * @param key the payload key
   * @param value the payload value
   */
  static void putValue(final Metadata metadata, final String key, final Value value) {
    switch (value.getKindCase()) {
      case STRING_VALUE -> metadata.put(key, value.getStringValue());
      case INTEGER_VALUE -> metadata.put(key, value.getIntegerValue());
      case DOUBLE_VALUE -> metadata.put(key, value.getDoubleValue());
      case BOOL_VALUE -> metadata.put(key, String.valueOf(value.getBoolValue()));
      default -> {
        // null, list or struct values: not part of the payload contract — skipped
      }
    }
  }
}
