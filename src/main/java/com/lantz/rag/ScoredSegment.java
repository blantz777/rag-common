package com.lantz.rag;

import dev.langchain4j.data.segment.TextSegment;

/**
 * One search hit.
 *
 * @param score Qdrant's similarity score
 * @param segment the decoded chunk text and metadata
 */
public record ScoredSegment(float score, TextSegment segment) {}
