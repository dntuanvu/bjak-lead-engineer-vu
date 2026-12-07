package com.vudinh.careerai;

import com.vudinh.careerai.knowledge.KnowledgeBase;
import com.vudinh.careerai.retrieval.Bm25Index;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Full context with the API key forced empty, so this never calls the real provider. */
@SpringBootTest(properties = "careerai.llm.api-key=")
@AutoConfigureMockMvc
class CareerAiApplicationTest {

    @Autowired
    KnowledgeBase knowledgeBase;

    @Autowired
    Bm25Index bm25Index;

    @Autowired
    MockMvc mvc;

    @Test
    void contextLoadsKnowledgeAndIndex() {
        assertThat(knowledgeBase.size()).isEqualTo(24);
        assertThat(bm25Index.search("DBS market data", 1)).isNotEmpty();
    }

    @Test
    void askWithoutApiKeyReturnsDegradedProviderUnavailable() throws Exception {
        mvc.perform(post("/api/ask").contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"What did Vu do at DBS?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROVIDER_UNAVAILABLE"))
                .andExpect(jsonPath("$.degraded").value(true))
                .andExpect(jsonPath("$.diagnostics.providerFailure").value("NOT_CONFIGURED"));
    }

    @Test
    void blankOrOversizedQuestionIsRejected() throws Exception {
        mvc.perform(post("/api/ask").contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"  \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/ask").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"" + "x".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest());
    }
}
