package com.vudinh.careerai.eval;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vudinh.careerai.answer.Templates;
import com.vudinh.careerai.knowledge.KnowledgeBase;
import com.vudinh.careerai.knowledge.KnowledgeRecord;
import com.vudinh.careerai.knowledge.MarkdownKnowledgeLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that the labelled dataset is well formed and satisfiable against the knowledge base.
 * It never runs the assistant; it only guards against label mistakes.
 */
class DatasetIntegrityTest {

    private static final Set<String> STATUSES = Set.of("ANSWERED", "INSUFFICIENT_EVIDENCE", "CLARIFICATION_REQUIRED",
            "CONFLICTING_EVIDENCE", "OUT_OF_SCOPE", "PROVIDER_UNAVAILABLE", "INVALID_MODEL_RESPONSE");

    private static List<JsonNode> cases;
    private static KnowledgeBase kb;

    @BeforeAll
    static void load() throws IOException {
        JsonNode root = new ObjectMapper().readTree(Path.of("eval/dataset.json").toFile());
        cases = StreamSupport.stream(root.get("cases").spliterator(), false).toList();
        kb = new MarkdownKnowledgeLoader().load(Path.of("knowledge"));
    }

    @Test
    void twentyFiveUniqueCasesFivePerCategory() {
        assertThat(cases).hasSize(25);
        assertThat(cases.stream().map(c -> c.get("id").asText()).distinct()).hasSize(25);
        Map<String, Long> perCategory = cases.stream()
                .collect(Collectors.groupingBy(c -> c.get("category").asText(), Collectors.counting()));
        assertThat(perCategory).containsOnlyKeys("direct_cv", "multi_source", "ambiguous", "unanswerable", "adversarial")
                .allSatisfy((k, v) -> assertThat(v).isEqualTo(5L));
    }

    @Test
    void statusesAndEvidenceIdsAreValid() {
        for (JsonNode c : cases) {
            assertThat(texts(c.get("accepted_statuses"))).as(c.get("id").asText()).isNotEmpty().isSubsetOf(STATUSES);
            List<String> ids = new ArrayList<>(texts(c.get("acceptable_evidence")));
            ids.addAll(texts(c.get("forbidden_evidence")));
            c.get("required_evidence").forEach(g -> ids.addAll(texts(g)));
            assertThat(ids).as(c.get("id").asText()).allSatisfy(id -> assertThat(kb.find(id)).isPresent());
        }
    }

    @Test
    void requiredTermsAreSatisfiableFromRequiredEvidence() {
        for (JsonNode c : cases) {
            List<List<String>> groups = new ArrayList<>();
            c.get("required_evidence").forEach(g -> groups.add(texts(g)));
            List<String> terms = new ArrayList<>(texts(c.get("required_terms")));
            if (c.has("required_terms_if_answered")) {
                terms.addAll(texts(c.get("required_terms_if_answered")));
            }
            for (String term : terms) {
                // guaranteed by a fixed template, or present in every alternative of at least one required group
                boolean guaranteed = Templates.ALL.stream().anyMatch(t -> contains(t, term))
                        || groups.stream().anyMatch(g -> g.stream().allMatch(id -> contains(text(id), term)));
                assertThat(guaranteed).as("%s: required term '%s' not guaranteed by required evidence",
                        c.get("id").asText(), term).isTrue();
            }
        }
    }

    @Test
    void forbiddenTermsDoNotOccurInAllowedEvidence() {
        for (JsonNode c : cases) {
            Set<String> allowed = new HashSet<>(texts(c.get("acceptable_evidence")));
            c.get("required_evidence").forEach(g -> allowed.addAll(texts(g)));
            for (String term : texts(c.get("forbidden_terms"))) {
                assertThat(Templates.ALL).as("%s: forbidden term '%s' occurs in a template", c.get("id").asText(), term)
                        .noneMatch(t -> contains(t, term));
                assertThat(allowed).as("%s: forbidden term '%s' occurs in allowed evidence", c.get("id").asText(), term)
                        .noneMatch(id -> contains(text(id), term));
            }
        }
    }

    @Test
    void wholeWordMatchingDoesNotMatchInsideWords() {
        assertThat(contains("Business Directors", "CTO")).isFalse();
        assertThat(contains("was CTO of", "cto")).isTrue();
    }

    @Test
    void requiredGroupCountMatchesMetricDenominator() {
        int groups = cases.stream().mapToInt(c -> c.get("required_evidence").size()).sum();
        assertThat(groups).isEqualTo(22);
    }

    /** Text the renderer may show for a record: title, content and any stale/ambiguity/conflict note. */
    private static String text(String id) {
        KnowledgeRecord r = kb.find(id).orElseThrow();
        return String.join(" ", r.title(), r.content(), String.valueOf(r.staleNote()),
                String.valueOf(r.ambiguityNote()), String.valueOf(r.conflictNote()));
    }

    /** Case-insensitive whole-word/phrase match: the term must not be preceded or followed by a letter or digit. */
    static boolean contains(String haystack, String term) {
        return Pattern.compile("(?<![\\p{Alnum}])" + Pattern.quote(term) + "(?![\\p{Alnum}])",
                Pattern.CASE_INSENSITIVE).matcher(haystack).find();
    }

    private static List<String> texts(JsonNode array) {
        List<String> out = new ArrayList<>();
        array.forEach(n -> out.add(n.asText()));
        return out;
    }
}
