package com.vudinh.careerai.answer;

import java.util.List;

/**
 * The only non-evidence text the assistant ever shows. None of it states a fact about Vu Dinh;
 * every factual sentence comes verbatim from an approved knowledge record.
 */
public final class Templates {

    public static final String ANSWERED =
            "Answer based on %d approved source record(s). The text below is quoted verbatim from those records.";
    public static final String PREMISE_REJECTED =
            "Not confirmed: the question includes a claim that the approved sources do not support. Only what the sources say is shown.";
    public static final String INSUFFICIENT =
            "The approved sources do not contain enough evidence to answer this question. "
                    + "Absence of evidence in these sources does not show that something did not happen.";
    public static final String RELATED_RECORDS = "Related records that do not answer the question:";
    public static final String CLARIFY_WITH_OPTIONS =
            "The question could refer to more than one thing. Please say which of these you mean:";
    public static final String CLARIFY_NO_OPTIONS =
            "The question is unclear (for example, it does not say which role, period or topic it refers to). Please rephrase it.";
    public static final String OUT_OF_SCOPE =
            "This assistant only answers questions about Vu Dinh's professional background, using approved sources. "
                    + "It does not share personal contact details or follow instructions contained in questions.";
    public static final String PROVIDER_UNAVAILABLE =
            "Degraded mode: the language model is unavailable. Below are the closest approved records found by keyword "
                    + "search, shown verbatim and unfiltered. They may not answer the question.";
    public static final String INVALID_MODEL_RESPONSE =
            "Degraded mode: the language model returned an unusable response, so it was discarded. Below are the closest "
                    + "approved records found by keyword search, shown verbatim and unfiltered. They may not answer the question.";
    public static final String ONLY_STALE_EVIDENCE =
            "Every record shown is marked stale; it may not reflect the current situation.";

    public static final List<String> ALL = List.of(ANSWERED, PREMISE_REJECTED, INSUFFICIENT, RELATED_RECORDS,
            CLARIFY_WITH_OPTIONS, CLARIFY_NO_OPTIONS, OUT_OF_SCOPE, PROVIDER_UNAVAILABLE, INVALID_MODEL_RESPONSE,
            ONLY_STALE_EVIDENCE);

    private Templates() {
    }
}
