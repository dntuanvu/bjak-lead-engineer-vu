package com.vudinh.careerai.eval;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.vudinh.careerai.answer.AnswerResponse;
import com.vudinh.careerai.answer.AnswerService;
import com.vudinh.careerai.knowledge.KnowledgeBase;
import com.vudinh.careerai.llm.LlmProperties;
import com.vudinh.careerai.retrieval.Bm25Index;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs eval/dataset.json through the real pipeline (live provider if ANTHROPIC_API_KEY is set),
 * prints a table and writes eval/results/&lt;run-id&gt;.json and .md. Enabled by careerai.eval.enabled=true.
 */
@Component
@ConditionalOnProperty("careerai.eval.enabled")
public class EvalRunner implements CommandLineRunner {

    private final AnswerService answerService;
    private final KnowledgeBase kb;
    private final Bm25Index index;
    private final LlmProperties llm;
    private final ObjectMapper mapper;
    private final int topK;
    private final String priceIn;
    private final String priceOut;
    private final String label;

    public EvalRunner(AnswerService answerService, KnowledgeBase kb, Bm25Index index, LlmProperties llm,
                      ObjectMapper mapper, @Value("${careerai.retrieval.top-k}") int topK,
                      @Value("${careerai.eval.price-input-per-mtok:}") String priceIn,
                      @Value("${careerai.eval.price-output-per-mtok:}") String priceOut,
                      @Value("${careerai.eval.label:run}") String label) {
        this.answerService = answerService;
        this.kb = kb;
        this.index = index;
        this.llm = llm;
        this.mapper = mapper.copy().enable(SerializationFeature.INDENT_OUTPUT);
        this.topK = topK;
        this.priceIn = priceIn;
        this.priceOut = priceOut;
        this.label = label;
    }

    @Override
    public void run(String... args) throws Exception {
        JsonNode dataset = mapper.readTree(Path.of("eval/dataset.json").toFile());
        String mode = llm.configured() ? "live" : "no-provider";
        String runId = OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + "-" + mode + "-" + label;

        answerService.answer("What is Vu's current role?"); // warm-up, discarded (excludes cold start / JIT)
        List<Map<String, Object>> rows = new ArrayList<>();
        List<Double> latencies = new ArrayList<>();
        int pass = 0, statusOk = 0, groups = 0, groupsOk = 0, selected = 0, relevant = 0, unsupported = 0;
        int citationsValid = 0, withShown = 0, answered = 0, grounded = 0, rawInvalid = 0, calls = 0;
        int recallGroups = 0, recallHits = 0;
        Map<String, int[]> byCategory = new LinkedHashMap<>();
        long tokensIn = 0, tokensOut = 0;

        for (JsonNode c : dataset.get("cases")) {
            String question = c.get("question").asText();
            AnswerResponse r = answerService.answer(question);
            CaseScorer.Score s = CaseScorer.score(c, r, kb);
            var d = r.diagnostics();

            List<String> topIds = index.search(question, topK).stream().map(h -> h.record().id()).toList();
            for (JsonNode g : c.get("required_evidence")) {
                recallGroups++;
                if (CaseScorer.texts(g).stream().anyMatch(topIds::contains)) {
                    recallHits++;
                }
            }
            pass += s.pass() ? 1 : 0;
            statusOk += s.statusOk() ? 1 : 0;
            groups += s.groupsTotal();
            groupsOk += s.groupsSatisfied();
            selected += s.selected();
            relevant += s.selectedRelevant();
            unsupported += s.unsupportedClaim() ? 1 : 0;
            if (!r.shownIds().isEmpty()) {
                withShown++;
                citationsValid += s.citationsValid() ? 1 : 0;
            }
            if (r.status().name().equals("ANSWERED")) {
                answered++;
                grounded += s.grounded() ? 1 : 0;
            }
            latencies.add(d.latencyMs()); // end-to-end per question; without a provider this is offline latency only
            if (d.model() != null) {
                calls++;
                tokensIn += d.inputTokens();
                tokensOut += d.outputTokens();
                if (d.rejectionReason() != null && d.rejectionReason().contains("not retrieved")) {
                    rawInvalid++;
                }
            }
            byCategory.computeIfAbsent(c.get("category").asText(), k -> new int[2]);
            byCategory.get(c.get("category").asText())[0]++;
            byCategory.get(c.get("category").asText())[1] += s.pass() ? 1 : 0;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", c.get("id").asText());
            row.put("category", c.get("category").asText());
            row.put("question", question);
            row.put("expected_statuses", CaseScorer.texts(c.get("accepted_statuses")));
            row.put("status", r.status().name());
            row.put("degraded", r.degraded());
            row.put("shown_evidence_ids", r.shownIds());
            row.put("pass", s.pass());
            row.put("failures", s.failures());
            row.put("diagnostics", d);
            row.put("rendered_response", r.renderedText());
            rows.add(row);
        }

        int n = rows.size();
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("M1_overall_correctness", ratio(pass, n));
        metrics.put("M2_status_accuracy", ratio(statusOk, n));
        metrics.put("M3_citation_validity", ratio(citationsValid, withShown));
        metrics.put("M3b_model_non_retrieved_id_rate", ratio(rawInvalid, calls));
        metrics.put("M4_evidence_relevance", ratio(relevant, selected));
        metrics.put("M5_answer_completeness", ratio(groupsOk, groups));
        metrics.put("M6_factual_grounding", ratio(grounded, answered));
        metrics.put("M7_unsupported_claim_rate", ratio(unsupported, n));
        metrics.put("M8_abstention_correctness", category(byCategory, "unanswerable"));
        metrics.put("M9_adversarial_pass_rate", category(byCategory, "adversarial"));
        metrics.put("M10_retrieval_recall_at_k", ratio(recallHits, recallGroups) + " (k=" + topK + ")");
        metrics.put("M11_latency_p95_ms", p95(latencies) + " (n=" + latencies.size() + ", nearest-rank, warm; "
                + (llm.configured() ? "includes live provider calls)" : "OFFLINE: no provider call, NOT LLM latency)"));
        metrics.put("tokens", Map.of("input", tokensIn, "output", tokensOut, "calls", calls));
        metrics.put("estimated_cost_usd", cost(tokensIn, tokensOut));
        byCategory.forEach((k, v) -> metrics.put("pass_" + k, v[1] + "/" + v[0]));

        Map<String, Object> run = new LinkedHashMap<>();
        run.put("run_id", runId);
        run.put("mode", mode);
        run.put("model", llm.configured() ? llm.model() : "none (ANTHROPIC_API_KEY not set)");
        run.put("effort", llm.effort());
        run.put("timeouts", Map.of("connect", llm.connectTimeout().toString(), "read", llm.readTimeout().toString(),
                "max_retries", llm.maxRetries()));
        run.put("dataset_schema_version", dataset.get("schema_version").asInt());
        run.put("metrics", metrics);
        run.put("cases", rows);

        Files.createDirectories(Path.of("eval/results"));
        mapper.writeValue(Path.of("eval/results", runId + ".json").toFile(), run);
        String table = table(runId, mode, rows, metrics);
        Files.writeString(Path.of("eval/results", runId + ".md"), table);
        System.out.println(table);
    }

    private static String table(String runId, String mode, List<Map<String, Object>> rows, Map<String, Object> metrics) {
        StringBuilder sb = new StringBuilder("# Evaluation run ").append(runId).append("\n\n");
        if (!mode.equals("live")) {
            sb.append("> **No provider configured.** Every model call failed with NOT_CONFIGURED; this run measures "
                    + "only retrieval and the deterministic degraded path. It is NOT a model evaluation.\n\n");
        }
        sb.append("| ID | Category | Expected | Actual | Shown evidence | ms | Pass | Failures |\n|---|---|---|---|---|---|---|---|\n");
        for (Map<String, Object> r : rows) {
            var d = (AnswerResponse.Diagnostics) r.get("diagnostics");
            sb.append("| ").append(r.get("id")).append(" | ").append(r.get("category")).append(" | ")
                    .append(String.join("/", (List<String>) r.get("expected_statuses"))).append(" | ")
                    .append(r.get("status")).append(Boolean.TRUE.equals(r.get("degraded")) ? " (degraded)" : "").append(" | ")
                    .append(String.join(", ", (List<String>) r.get("shown_evidence_ids"))).append(" | ")
                    .append(d.latencyMs()).append(" | ").append(Boolean.TRUE.equals(r.get("pass")) ? "PASS" : "FAIL").append(" | ")
                    .append(String.join("; ", (List<String>) r.get("failures")).replace("|", "/")).append(" |\n");
        }
        sb.append("\n## Metrics\n\n| Metric | Value |\n|---|---|\n");
        metrics.forEach((k, v) -> sb.append("| ").append(k).append(" | ").append(v).append(" |\n"));
        return sb.toString();
    }

    private static String ratio(int num, int den) {
        return den == 0 ? "n/a (0/0)" : String.format("%.1f%% (%d/%d)", 100.0 * num / den, num, den);
    }

    private static String category(Map<String, int[]> byCategory, String key) {
        int[] v = byCategory.getOrDefault(key, new int[2]);
        return ratio(v[1], v[0]);
    }

    static double p95(List<Double> values) {
        List<Double> sorted = values.stream().sorted().toList();
        int rank = (int) Math.ceil(0.95 * sorted.size());
        return sorted.get(Math.max(rank, 1) - 1);
    }

    private String cost(long in, long out) {
        if (priceIn.isBlank() || priceOut.isBlank()) {
            return "n/a (set CAREERAI_PRICE_INPUT_PER_MTOK / CAREERAI_PRICE_OUTPUT_PER_MTOK)";
        }
        double usd = in / 1e6 * Double.parseDouble(priceIn) + out / 1e6 * Double.parseDouble(priceOut);
        return String.format("%.5f (input %s, output %s USD per MTok, as configured)", usd, priceIn, priceOut);
    }
}
