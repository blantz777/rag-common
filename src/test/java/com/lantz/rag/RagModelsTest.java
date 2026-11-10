package com.lantz.rag;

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
