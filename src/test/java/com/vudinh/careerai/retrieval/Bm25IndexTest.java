package com.vudinh.careerai.retrieval;

import com.vudinh.careerai.knowledge.KnowledgeBase;
import com.vudinh.careerai.knowledge.MarkdownKnowledgeLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Retrieval relevance against the real committed knowledge base. */
class Bm25IndexTest {

    private static Bm25Index index;

    @BeforeAll
    static void load() {
        KnowledgeBase kb = new MarkdownKnowledgeLoader().load(Path.of("knowledge"));
        index = new Bm25Index(kb.records());
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Where did Vu do his master's degree?           | cv-edu-nus",
            "What is his current role?                      | cv-exp-panunited",
            "What did he do at DBS?                         | cv-exp-dbs",
            "Has he implemented SSO with Keycloak?          | cv-exp-zillearn",
            "Which company was his first job?               | cv-exp-capgemini",
            "Has he worked with AS/400 and RPG?             | cv-exp-ibm",
            "Has he mentored junior developers?             | cv-exp-manulife",
            "How was this assistant built with AI?          | proj-careerai-ai-usage",
    })
    void expectedRecordIsTopHit(String question, String expectedId) {
        List<Bm25Index.Hit> hits = index.search(question, 5);
        assertThat(hits).isNotEmpty();
        assertThat(hits.get(0).record().id()).isEqualTo(expectedId);
    }

    @Test
    void bothSidesOfTheGraduationDateAmbiguityAreRetrieved() {
        List<String> ids = index.search("When did he graduate from his bachelor and start his first job?", 6)
                .stream().map(h -> h.record().id()).toList();
        assertThat(ids).contains("cv-edu-hcmus", "cv-exp-capgemini");
    }

    @Test
    void outOfVocabularyQueryReturnsNothing() {
        assertThat(index.search("favourite pizza topping recipe", 5)).isEmpty();
    }

    @Test
    void resultsAreDeterministicAndBounded() {
        List<Bm25Index.Hit> first = index.search("java spring boot", 3);
        assertThat(first).hasSizeLessThanOrEqualTo(3);
        assertThat(index.search("java spring boot", 3)).isEqualTo(first);
    }
}
