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

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import java.util.List;
import org.junit.jupiter.api.Test;

class RagModelsTest {

  @Test
  void embeddingModelProducesContractDimension() {
    EmbeddingModel model = RagModels.embeddingModel();
    assertThat(model.embed("hello").content().vector()).hasSize(RagContract.DIMENSION);
  }

  @Test
  void splitterUsesContractChunkSize() {
    String text = "word ".repeat(2000);
    List<TextSegment> segments = RagModels.documentSplitter().split(Document.from(text));
    assertThat(segments).hasSizeGreaterThan(1);
    assertThat(segments).allSatisfy(s -> assertThat(s.text().length()).isLessThanOrEqualTo(2048));
  }

  @Test
  void contractKeysMatchLangChain4jQdrantLayout() {
    assertThat(RagContract.TEXT_SEGMENT).isEqualTo("text_segment");
    assertThat(RagContract.KEYWORD_INDEXED)
        .containsExactly(RagContract.PATH, RagContract.TEXT_HASH, RagContract.SOURCE);
  }
}
