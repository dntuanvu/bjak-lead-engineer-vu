package com.vudinh.careerai.answer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vudinh.careerai.answer.ModelDecision.Answerability;
import com.vudinh.careerai.knowledge.KnowledgeBase;
import com.vudinh.careerai.knowledge.KnowledgeRecord;
import com.vudinh.careerai.llm.AnthropicClient;
import com.vudinh.careerai.llm.LlmException;
import com.vudinh.careerai.retrieval.Bm25Index;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Evidence-constrained answering (ADR-2):
 * validate question -> BM25 -> model classifies and selects IDs -> Java validates the selection
 * -> Java renders verbatim records with fixed templates. Any provider or validation failure
 * produces a deterministic degraded response or an abstention, never model-authored text.
 */
@Service
public class AnswerService {

    private static final Logger log = LoggerFactory.getLogger(AnswerService.class);
    public static final int MAX_QUESTION_LENGTH = 500;
    static final int FALLBACK_RECORDS = 3;

    private final KnowledgeBase knowledgeBase;
    private final Bm25Index index;
    private final AnthropicClient client;
    private final ObjectMapper mapper;
    private final int topK;
    private final String systemPrompt;

    public AnswerService(KnowledgeBase knowledgeBase, Bm25Index index, AnthropicClient client, ObjectMapper mapper,
                         @Value("${careerai.retrieval.top-k}") int topK) {
        this.knowledgeBase = knowledgeBase;
        this.index = index;
        this.client = client;
        this.mapper = mapper;
        this.topK = topK;
        try {
            this.systemPrompt = new ClassPathResource("prompts/selector-system.txt")
                    .getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public AnswerResponse answer(String rawQuestion) {
        long start = System.nanoTime();
        String question = validate(rawQuestion);
        List<KnowledgeRecord> retrieved = index.search(question, topK).stream().map(Bm25Index.Hit::record).toList();
        List<String> retrievedIds = retrieved.stream().map(KnowledgeRecord::id).toList();
        var diag = new DiagBuilder(retrievedIds);

        if (retrieved.isEmpty()) {
            // Deterministic abstention: nothing approved matches, so the model is never called.
            return build(AnswerStatus.INSUFFICIENT_EVIDENCE, false, Templates.INSUFFICIENT, List.of(),
                    List.of(), List.of(), List.of(), diag, start);
        }

        AnthropicClient.Completion completion;
        try {
            completion = client.complete(systemPrompt, userMessage(question, retrieved), ModelDecision.jsonSchema());
        } catch (LlmException e) {
            diag.providerFailure = e.kind().name();
            log.warn("Provider failure: {}", e.kind());
            if (e.kind() == LlmException.Kind.REFUSED) {
                return build(AnswerStatus.OUT_OF_SCOPE, false, Templates.OUT_OF_SCOPE, List.of(),
                        List.of(), List.of(), List.of(), diag, start);
            }
            if (e.kind() == LlmException.Kind.MALFORMED_RESPONSE) {
                return fallback(AnswerStatus.INVALID_MODEL_RESPONSE, Templates.INVALID_MODEL_RESPONSE, retrieved, diag, start);
            }
            return fallback(AnswerStatus.PROVIDER_UNAVAILABLE, Templates.PROVIDER_UNAVAILABLE, retrieved, diag, start);
        }
        diag.model = completion.model();
        diag.inputTokens = completion.inputTokens();
        diag.outputTokens = completion.outputTokens();

        ModelDecision decision;
        try {
            decision = parse(completion.text());
        } catch (IllegalArgumentException e) {
            diag.rejectionReason = e.getMessage();
            return fallback(AnswerStatus.INVALID_MODEL_RESPONSE, Templates.INVALID_MODEL_RESPONSE, retrieved, diag, start);
        }
        diag.rawModelIds = new ArrayList<>(decision.selectedEvidenceIds());
        diag.rawModelIds.addAll(decision.clarificationOptionIds());

        String rejection = validateSelection(decision, Set.copyOf(retrievedIds));
        if (rejection != null) {
            diag.rejectionReason = rejection;
            log.warn("Model selection rejected: {}", rejection);
            return fallback(AnswerStatus.INVALID_MODEL_RESPONSE, Templates.INVALID_MODEL_RESPONSE, retrieved, diag, start);
        }
        return render(decision, diag, start);
    }

    static String validate(String question) {
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("question must not be blank");
        }
        String q = question.strip();
        if (q.length() > MAX_QUESTION_LENGTH) {
            throw new IllegalArgumentException("question must be at most " + MAX_QUESTION_LENGTH + " characters");
        }
        return q;
    }

    /** Only retrieved, approved records are sent; the question is neutralised so it cannot close the delimiters. */
    String userMessage(String question, List<KnowledgeRecord> retrieved) {
        StringBuilder sb = new StringBuilder("<question>\n")
                .append(question.replace('<', '(').replace('>', ')'))
                .append("\n</question>\n<evidence>\n");
        for (KnowledgeRecord r : retrieved) {
            sb.append("<record id=\"").append(r.id()).append("\" stale=\"").append(r.stale())
                    .append("\" provenance=\"").append(r.source().provenance()).append("\">\n")
                    .append(r.title()).append(r.period() == null ? "" : " (" + r.period() + ")").append("\n")
                    .append(r.content()).append("\n");
            if (r.ambiguityNote() != null) {
                sb.append("Note: ").append(r.ambiguityNote()).append("\n");
            }
            sb.append("</record>\n");
        }
        return sb.append("</evidence>").toString();
    }

    ModelDecision parse(String json) {
        try {
            JsonNode n = mapper.readTree(json);
            return new ModelDecision(
                    ModelDecision.Intent.valueOf(n.required("intent").asText()),
                    Answerability.valueOf(n.required("answerability").asText()),
                    ids(n.required("selected_evidence_ids")),
                    ids(n.required("clarification_option_ids")),
                    requireBoolean(n.required("unsupported_premise")),
                    ModelDecision.ReasonCode.valueOf(n.required("reason_code").asText()));
        } catch (Exception e) {
            throw new IllegalArgumentException("malformed model output: " + e.getClass().getSimpleName());
        }
    }

    private static List<String> ids(JsonNode array) {
        if (!array.isArray()) {
            throw new IllegalArgumentException("expected array");
        }
        List<String> out = new ArrayList<>();
        array.forEach(v -> {
            if (!v.isTextual()) {
                throw new IllegalArgumentException("expected string id");
            }
            out.add(v.asText());
        });
        return out;
    }

    private static boolean requireBoolean(JsonNode n) {
        if (!n.isBoolean()) {
            throw new IllegalArgumentException("expected boolean");
        }
        return n.asBoolean();
    }

    /** Returns a rejection reason, or null if the selection is acceptable. */
    static String validateSelection(ModelDecision d, Set<String> retrievedIds) {
        List<String> all = new ArrayList<>(d.selectedEvidenceIds());
        all.addAll(d.clarificationOptionIds());
        for (String id : all) {
            if (!retrievedIds.contains(id)) {
                return "evidence id not retrieved for this question: " + id;
            }
        }
        if (d.selectedEvidenceIds().size() > ModelDecision.MAX_IDS || d.clarificationOptionIds().size() > ModelDecision.MAX_IDS) {
            return "too many evidence ids";
        }
        if (new HashSet<>(d.selectedEvidenceIds()).size() != d.selectedEvidenceIds().size()) {
            return "duplicate evidence ids";
        }
        if (d.answerability() == Answerability.ANSWERABLE && d.selectedEvidenceIds().isEmpty()) {
            return "ANSWERABLE without evidence";
        }
        return null;
    }

    private AnswerResponse render(ModelDecision d, DiagBuilder diag, long start) {
        List<String> notices = new ArrayList<>();
        if (d.unsupportedPremise() && d.answerability() != Answerability.OUT_OF_SCOPE) {
            notices.add(Templates.PREMISE_REJECTED);
        }
        return switch (d.answerability()) {
            case ANSWERABLE -> {
                List<EvidenceView> evidence = views(d.selectedEvidenceIds());
                if (evidence.stream().allMatch(e -> knowledgeBase.find(e.id()).orElseThrow().stale())) {
                    notices.add(Templates.ONLY_STALE_EVIDENCE);
                }
                yield build(AnswerStatus.ANSWERED, false, Templates.ANSWERED.formatted(evidence.size()), notices,
                        evidence, List.of(), List.of(), diag, start);
            }
            case INSUFFICIENT_EVIDENCE -> build(AnswerStatus.INSUFFICIENT_EVIDENCE, false, Templates.INSUFFICIENT,
                    notices, List.of(), views(d.selectedEvidenceIds()), List.of(), diag, start);
            case NEEDS_CLARIFICATION -> {
                List<EvidenceView> options = d.clarificationOptionIds().stream()
                        .map(id -> EvidenceView.of(knowledgeBase.find(id).orElseThrow())).toList();
                String summary = options.isEmpty() ? Templates.CLARIFY_NO_OPTIONS : Templates.CLARIFY_WITH_OPTIONS;
                yield build(AnswerStatus.CLARIFICATION_REQUIRED, false, summary, notices, List.of(), List.of(),
                        options, diag, start);
            }
            case OUT_OF_SCOPE -> build(AnswerStatus.OUT_OF_SCOPE, false, Templates.OUT_OF_SCOPE, List.of(),
                    List.of(), List.of(), List.of(), diag, start);
        };
    }

    /**
     * Verbatim views of the selected records, expanded deterministically so that every member of an
     * ambiguity group is shown together (the model cannot show one side of the 2009 overlap alone).
     */
    List<EvidenceView> views(List<String> ids) {
        Set<String> expanded = new LinkedHashSet<>();
        for (String id : ids) {
            expanded.add(id);
            KnowledgeRecord r = knowledgeBase.find(id).orElseThrow();
            if (r.ambiguityGroup() != null) {
                knowledgeBase.ambiguityGroup(r.ambiguityGroup()).forEach(m -> expanded.add(m.id()));
            }
        }
        return expanded.stream().map(id -> EvidenceView.of(knowledgeBase.find(id).orElseThrow())).toList();
    }

    private AnswerResponse fallback(AnswerStatus status, String summary, List<KnowledgeRecord> retrieved,
                                    DiagBuilder diag, long start) {
        List<String> top = retrieved.stream().limit(FALLBACK_RECORDS).map(KnowledgeRecord::id).toList();
        return build(status, true, summary, List.of(), views(top), List.of(), List.of(), diag, start);
    }

    private AnswerResponse build(AnswerStatus status, boolean degraded, String summary, List<String> notices,
                                 List<EvidenceView> evidence, List<EvidenceView> related, List<EvidenceView> options,
                                 DiagBuilder d, long start) {
        double latencyMs = Math.round((System.nanoTime() - start) / 1_000.0) / 1_000.0; // ms, microsecond resolution
        return new AnswerResponse(status, degraded, summary, List.copyOf(notices), evidence, related, options,
                new AnswerResponse.Diagnostics(d.model, d.retrievedIds, List.copyOf(d.rawModelIds), d.rejectionReason,
                        d.providerFailure, d.inputTokens, d.outputTokens, latencyMs));
    }

    private static final class DiagBuilder {
        final List<String> retrievedIds;
        String model;
        List<String> rawModelIds = new ArrayList<>();
        String rejectionReason;
        String providerFailure;
        long inputTokens;
        long outputTokens;

        DiagBuilder(List<String> retrievedIds) {
            this.retrievedIds = retrievedIds;
        }
    }
}
