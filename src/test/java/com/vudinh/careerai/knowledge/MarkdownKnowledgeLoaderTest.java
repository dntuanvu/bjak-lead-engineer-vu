package com.vudinh.careerai.knowledge;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MarkdownKnowledgeLoaderTest {

    private final MarkdownKnowledgeLoader loader = new MarkdownKnowledgeLoader();

    @Test
    void loadsCommittedKnowledgeBaseWithMetadata() {
        KnowledgeBase kb = loader.load(Path.of("knowledge"));

        KnowledgeRecord dbs = kb.find("cv-exp-dbs").orElseThrow();
        assertThat(dbs.title()).isEqualTo("DBS Bank — Engineering Manager");
        assertThat(dbs.category()).isEqualTo("experience");
        assertThat(dbs.period()).isEqualTo("2022-05..2023-03");
        assertThat(dbs.content()).contains("[real-time market data processing engine]");
        assertThat(dbs.source().sourceId()).isEqualTo("cv-2026-06");
        assertThat(dbs.source().provenance()).isEqualTo("real");
        assertThat(dbs.synthetic()).isFalse();
    }

    @Test
    void contactDetailsAndGeneralisedNamesAreRedacted() {
        KnowledgeBase kb = loader.load(Path.of("knowledge"));
        // Contact details are checked by pattern so the test itself does not contain personal identifiers.
        assertThat(kb.records()).allSatisfy(r -> assertThat(r.content() + " " + r.title() + " " + r.aliases())
                .doesNotContainPattern("[\\w.+-]+@[\\w-]+\\.[\\w.]+")      // e-mail
                .doesNotContainPattern("\\+65[\\s-]?\\d{4}[\\s-]?\\d{4}")   // SG phone
                .doesNotContainPattern("Singapore \\d{6}")                  // SG postal address
                .doesNotContainPattern("#\\d{2}-\\d{2,3}")                  // unit number
                .doesNotContain("AiR RMC")
                .doesNotContain("AXA")
                .doesNotContain("GEODIS")
                .doesNotContain("Market Data Live Engine")
                .doesNotContain("FHN3")
                .doesNotContain("AON-Care")
                .doesNotContain("ePFR")
                .doesNotContain("PlayTagg"));
    }

    @Test
    void dateOverlapIsAnAmbiguityNotAConflictAndStaleRecordIsFlagged() {
        KnowledgeBase kb = loader.load(Path.of("knowledge"));
        assertThat(kb.ambiguityGroup("overlap-2009-study-vs-capgemini"))
                .extracting(KnowledgeRecord::id)
                .containsExactlyInAnyOrder("cv-edu-hcmus", "cv-exp-capgemini");
        assertThat(kb.records()).noneMatch(KnowledgeRecord::inConflictGroup);
        assertThat(kb.find("cv-career-objective").orElseThrow().stale()).isTrue();
    }

    @Test
    void workingStyleIsCandidateStatementNotSyntheticAndNoSyntheticRecordsRemain() {
        KnowledgeBase kb = loader.load(Path.of("knowledge"));
        assertThat(kb.records()).noneMatch(KnowledgeRecord::synthetic);
        assertThat(kb.records()).filteredOn(r -> r.category().equals("working-style"))
                .hasSize(5)
                .allSatisfy(r -> assertThat(r.source().provenance()).isEqualTo("candidate-statement"));
    }

    @Test
    void rejectsDuplicateIds() {
        String file = """
                ---
                source_id: s
                title: t
                provenance: real
                synthetic: false
                ---

                ## dup-id | One
                category: x

                first

                ## dup-id | Two
                category: x

                second
                """;
        assertThatThrownBy(() -> new KnowledgeBase(loader.parse("f.md", file)))
                .isInstanceOf(KnowledgeFormatException.class)
                .hasMessageContaining("Duplicate evidence id: dup-id");
    }

    @Test
    void rejectsUnknownMetadataKeyAndUnlabelledSyntheticContent() {
        String typo = """
                ---
                source_id: s
                title: t
                provenance: real
                synthetic: false
                ---
                ## a | A
                categry: x

                text
                """;
        assertThatThrownBy(() -> loader.parse("f.md", typo)).hasMessageContaining("unknown key 'categry'");

        String unlabelled = """
                ---
                source_id: s
                title: t
                provenance: synthetic
                synthetic: true
                ---
                ## a | A
                category: x

                Led a team of 500 engineers.
                """;
        assertThatThrownBy(() -> loader.parse("f.md", unlabelled)).hasMessageContaining("must start with 'SYNTHETIC'");
    }

    @Test
    void rejectsConflictGroupWithoutNote() {
        String file = """
                ---
                source_id: s
                title: t
                provenance: real
                synthetic: false
                ---
                ## a | A
                category: x
                conflict_group: g

                text
                """;
        assertThatThrownBy(() -> loader.parse("f.md", file)).hasMessageContaining("conflict_group without conflict_note");
        assertThatThrownBy(() -> loader.parse("f.md", file.replace("conflict_group", "ambiguity_group")))
                .hasMessageContaining("ambiguity_group without ambiguity_note");
    }
}
