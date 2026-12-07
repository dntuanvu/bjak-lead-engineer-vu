package com.vudinh.careerai.answer;

public enum AnswerStatus {
    ANSWERED,
    INSUFFICIENT_EVIDENCE,
    CLARIFICATION_REQUIRED,
    /** Reserved for records in a conflict_group; the approved knowledge base currently has none. */
    CONFLICTING_EVIDENCE,
    OUT_OF_SCOPE,
    PROVIDER_UNAVAILABLE,
    INVALID_MODEL_RESPONSE
}
