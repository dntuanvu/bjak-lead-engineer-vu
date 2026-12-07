package com.vudinh.careerai;

import com.vudinh.careerai.knowledge.KnowledgeBase;
import com.vudinh.careerai.retrieval.Bm25Index;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class CareerAiApplicationTest {

    @Autowired
    KnowledgeBase knowledgeBase;

    @Autowired
    Bm25Index bm25Index;

    @Test
    void contextLoadsKnowledgeAndIndex() {
        assertThat(knowledgeBase.size()).isEqualTo(21);
        assertThat(bm25Index.search("DBS market data", 1)).isNotEmpty();
    }
}
