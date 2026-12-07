package com.vudinh.careerai.answer;

import java.util.List;

/**
 * Response contract. {@code summary} and {@code notices} are fixed templates; every factual string
 * is inside {@code evidence}, {@code relatedRecords} or {@code clarificationOptions} and is verbatim.
 */
public record AnswerResponse(
        AnswerStatus status,
        boolean degraded,
        String summary,
        List<String> notices,
        List<EvidenceView> evidence,
        List<EvidenceView> relatedRecords,
        List<EvidenceView> clarificationOptions,
        Diagnostics diagnostics) {

    /** Observability for evaluation; contains no prompt text and no credentials. */
    public record Diagnostics(
            String model,
            List<String> retrievedIds,
            List<String> rawModelIds,
            String rejectionReason,
            String providerFailure,
            long inputTokens,
            long outputTokens,
            double latencyMs) {
    }

    /** Exactly the text a user sees, in display order. The evaluation scores this string. */
    public String renderedText() {
        StringBuilder sb = new StringBuilder(summary).append("\n");
        notices.forEach(n -> sb.append(n).append("\n"));
        evidence.forEach(e -> sb.append("\n").append(e.render()));
        if (!relatedRecords.isEmpty()) {
            sb.append("\n").append(Templates.RELATED_RECORDS).append("\n");
            relatedRecords.forEach(e -> sb.append(e.render()));
        }
        clarificationOptions.forEach(o -> sb.append("- [").append(o.id()).append("] ").append(o.title())
                .append(o.period() == null ? "" : " (" + o.period() + ")").append("\n"));
        return sb.toString();
    }

    /** All evidence IDs shown to the user, for scoring. */
    public List<String> shownIds() {
        return java.util.stream.Stream.of(evidence, relatedRecords, clarificationOptions)
                .flatMap(List::stream).map(EvidenceView::id).distinct().toList();
    }
}
