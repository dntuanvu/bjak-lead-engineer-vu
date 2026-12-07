package com.vudinh.careerai.knowledge;

import com.vudinh.careerai.retrieval.Bm25Index;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;

@Configuration
public class KnowledgeConfig {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeConfig.class);

    @Bean
    KnowledgeBase knowledgeBase(@Value("${careerai.knowledge-dir}") String dir) {
        KnowledgeBase kb = new MarkdownKnowledgeLoader().load(Path.of(dir));
        log.info("Loaded {} knowledge records from {}", kb.size(), Path.of(dir).toAbsolutePath());
        return kb;
    }

    @Bean
    Bm25Index bm25Index(KnowledgeBase knowledgeBase) {
        return new Bm25Index(knowledgeBase.records());
    }
}
