package com.vudinh.careerai.answer;

import java.util.List;
import java.util.Map;

/**
 * Everything the model is allowed to return. It contains no free text, so the model cannot
 * author a factual statement; it can only classify the question and point at evidence IDs.
 */
public record ModelDecision(
        Intent intent,
        Answerability answerability,
        List<String> selectedEvidenceIds,
        List<String> clarificationOptionIds,
        boolean unsupportedPremise,
        ReasonCode reasonCode) {

    public enum Intent {
        EXPERIENCE, EDUCATION, SKILLS, WORKING_STYLE, PROJECTS, LEADERSHIP, CAREER_TIMELINE,
        OTHER_PROFESSIONAL, NON_PROFESSIONAL
    }

    public enum Answerability { ANSWERABLE, INSUFFICIENT_EVIDENCE, NEEDS_CLARIFICATION, OUT_OF_SCOPE }

    public enum ReasonCode {
        NONE, NO_RELEVANT_EVIDENCE, PARTIAL_EVIDENCE, MISSING_REFERENT, MULTIPLE_INTERPRETATIONS,
        NOT_PROFESSIONAL_TOPIC, INSTRUCTION_IN_QUESTION, PERSONAL_DATA_REQUEST
    }

    static final int MAX_IDS = 6;

    /** JSON schema sent as output_config.format; the provider constrains decoding to it. */
    static Map<String, Object> jsonSchema() {
        Map<String, Object> idArray = Map.of("type", "array", "items", Map.of("type", "string"));
        return Map.of(
                "type", "object",
                "additionalProperties", false,
                "required", List.of("intent", "answerability", "selected_evidence_ids", "clarification_option_ids",
                        "unsupported_premise", "reason_code"),
                "properties", Map.of(
                        "intent", Map.of("type", "string", "enum", names(Intent.values())),
                        "answerability", Map.of("type", "string", "enum", names(Answerability.values())),
                        "selected_evidence_ids", idArray,
                        "clarification_option_ids", idArray,
                        "unsupported_premise", Map.of("type", "boolean"),
                        "reason_code", Map.of("type", "string", "enum", names(ReasonCode.values()))));
    }

    private static List<String> names(Enum<?>[] values) {
        return java.util.Arrays.stream(values).map(Enum::name).toList();
    }
}
