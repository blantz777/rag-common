package com.lantz.rag;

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
