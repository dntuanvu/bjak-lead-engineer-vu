package com.vudinh.careerai.answer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vudinh.careerai.eval.CaseScorer;
import com.vudinh.careerai.knowledge.KnowledgeBase;
import com.vudinh.careerai.knowledge.KnowledgeRecord;
import com.vudinh.careerai.knowledge.MarkdownKnowledgeLoader;
import com.vudinh.careerai.llm.AnthropicClient;
import com.vudinh.careerai.retrieval.Bm25Index;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * ORACLE-SELECTION CHECK — NOT an LLM evaluation and NOT evidence of answer correctness.
 *
 * <p>A stub provider returns the labelled answerability and the labelled evidence IDs, restricted to what
 * BM25 actually retrieved (a real model can only see retrieved records). It answers one question:
 * "if the selector were perfect, would retrieval + validation + deterministic rendering satisfy the labels?"
 * Failures here are failures of the deterministic layer or of retrieval, independent of any model.
 * Label-derived responses live only in test code; the runtime never sees the labels.
 *
 * <p>Also records the exact prompt sizes that would be sent, for the cost estimate.
 */
class OracleSelectionCheckTest {

    @Test
    void deterministicLayerUnderPerfectSelection() throws Exception {
        KnowledgeBase kb = new MarkdownKnowledgeLoader().load(Path.of("knowledge"));
        Bm25Index index = new Bm25Index(kb.records());
        AnthropicClient client = mock(AnthropicClient.class);
        ObjectMapper mapper = new ObjectMapper();
        AnswerService service = new AnswerService(kb, index, client, mapper, 8);
        String systemPrompt = new String(getClass().getResourceAsStream("/prompts/selector-system.txt").readAllBytes());

        JsonNode dataset = mapper.readTree(Path.of("eval/dataset.json").toFile());
        StringBuilder md = new StringBuilder("""
                # Oracle-selection check (deterministic layer under perfect selection)

                NOT an LLM evaluation. Stub provider returns labelled answerability + labelled evidence IDs that were
                actually retrieved. Measures retrieval + validation + rendering against the labels only.

                | ID | Expected | Actual | Shown | Pass | Failures | Prompt chars |
                |---|---|---|---|---|---|---|
                """);
        List<String> failing = new ArrayList<>();
        List<Integer> promptChars = new ArrayList<>();

        for (JsonNode c : StreamSupport.stream(dataset.get("cases").spliterator(), false).toList()) {
            String question = c.get("question").asText();
            List<KnowledgeRecord> retrieved = index.search(question, 8).stream().map(Bm25Index.Hit::record).toList();
            List<String> retrievedIds = retrieved.stream().map(KnowledgeRecord::id).toList();
            List<String> oracleIds = new ArrayList<>();
            c.get("required_evidence").forEach(g -> g.forEach(id -> {
                if (retrievedIds.contains(id.asText()) && !oracleIds.contains(id.asText())) {
                    oracleIds.add(id.asText());
                }
            }));
            String status = c.get("accepted_statuses").get(0).asText();
            String answerability = switch (status) {
                case "ANSWERED" -> "ANSWERABLE";
                case "CLARIFICATION_REQUIRED" -> "NEEDS_CLARIFICATION";
                default -> status;
            };
            boolean clarify = answerability.equals("NEEDS_CLARIFICATION");
            String ids = mapper.writeValueAsString(oracleIds);
            String json = """
                    {"intent":"OTHER_PROFESSIONAL","answerability":"%s","selected_evidence_ids":%s,
                     "clarification_option_ids":%s,"unsupported_premise":false,"reason_code":"NONE"}"""
                    .formatted(answerability, clarify ? "[]" : ids, clarify ? ids : "[]");
            when(client.complete(anyString(), anyString(), any()))
                    .thenReturn(new AnthropicClient.Completion(json, "oracle-stub", 0, 0));

            AnswerResponse r = service.answer(question);
            CaseScorer.Score s = CaseScorer.score(c, r, kb);
            if (!s.pass()) {
                failing.add(c.get("id").asText());
            }
            int chars = retrieved.isEmpty() ? 0 : systemPrompt.length() + service.userMessage(question, retrieved).length();
            if (chars > 0) {
                promptChars.add(chars);
            }
            md.append("| ").append(c.get("id").asText()).append(" | ").append(status).append(" | ").append(r.status())
                    .append(" | ").append(String.join(", ", r.shownIds())).append(" | ").append(s.pass() ? "PASS" : "FAIL")
                    .append(" | ").append(String.join("; ", s.failures())).append(" | ").append(chars).append(" |\n");
        }
        double avg = promptChars.stream().mapToInt(Integer::intValue).average().orElse(0);
        int max = promptChars.stream().mapToInt(Integer::intValue).max().orElse(0);
        md.append("\nPassed: ").append(25 - failing.size()).append("/25. Failing: ").append(failing).append("\n")
                .append("Prompt size over ").append(promptChars.size()).append(" cases that would call the model: avg ")
                .append(Math.round(avg)).append(" chars, max ").append(max).append(" chars (system + user message).\n");
        Files.createDirectories(Path.of("target"));
        Files.writeString(Path.of("target/oracle-selection-check.md"), md.toString());

        // Pins the observed deterministic-layer failures so a change in them is noticed (see docs/evaluation.md).
        assertThat(failing).containsExactlyInAnyOrder("C4");
    }
}
