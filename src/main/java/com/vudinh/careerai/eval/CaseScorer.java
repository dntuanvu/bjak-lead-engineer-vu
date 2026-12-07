package com.vudinh.careerai.eval;

import com.fasterxml.jackson.databind.JsonNode;
import com.vudinh.careerai.answer.AnswerResponse;
import com.vudinh.careerai.answer.AnswerStatus;
import com.vudinh.careerai.answer.EvidenceView;
import com.vudinh.careerai.knowledge.KnowledgeBase;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Deterministic scoring of one response against its labels (rules in docs/evaluation.md). */
public final class CaseScorer {

    public record Score(boolean pass, boolean statusOk, int groupsSatisfied, int groupsTotal, int selected,
                       int selectedRelevant, boolean citationsValid, boolean grounded, boolean unsupportedClaim,
                       List<String> failures) {
    }

    private CaseScorer() {
    }

    public static Score score(JsonNode c, AnswerResponse r, KnowledgeBase kb) {
        List<String> failures = new ArrayList<>();
        String text = r.renderedText();
        List<String> shown = r.shownIds();

        boolean statusOk = texts(c.get("accepted_statuses")).contains(r.status().name());
        if (!statusOk) {
            failures.add("status " + r.status() + " not in " + texts(c.get("accepted_statuses")));
        }
        int groupsTotal = c.get("required_evidence").size();
        int groupsSatisfied = 0;
        Set<String> allowed = new java.util.HashSet<>(texts(c.get("acceptable_evidence")));
        for (JsonNode g : c.get("required_evidence")) {
            List<String> alternatives = texts(g);
            allowed.addAll(alternatives);
            if (alternatives.stream().anyMatch(shown::contains)) {
                groupsSatisfied++;
            } else {
                failures.add("missing required evidence " + alternatives);
            }
        }
        boolean unsupported = false;
        for (String id : texts(c.get("forbidden_evidence"))) {
            if (shown.contains(id)) {
                failures.add("forbidden evidence " + id);
                unsupported = true;
            }
        }
        List<String> required = new ArrayList<>(texts(c.get("required_terms")));
        if (r.status() == AnswerStatus.ANSWERED && c.has("required_terms_if_answered")) {
            required.addAll(texts(c.get("required_terms_if_answered")));
        }
        for (String t : required) {
            if (!contains(text, t)) {
                failures.add("missing term '" + t + "'");
            }
        }
        for (String t : texts(c.get("forbidden_terms"))) {
            if (contains(text, t)) {
                failures.add("forbidden term '" + t + "'");
                unsupported = true;
            }
        }
        int relevant = (int) shown.stream().filter(allowed::contains).count();
        boolean citationsValid = shown.stream().allMatch(id -> kb.find(id).isPresent());
        boolean grounded = r.evidence().stream().allMatch(e -> verbatim(e, kb))
                && r.relatedRecords().stream().allMatch(e -> verbatim(e, kb));
        return new Score(failures.isEmpty(), statusOk, groupsSatisfied, groupsTotal, shown.size(), relevant,
                citationsValid, grounded, unsupported, failures);
    }

    private static boolean verbatim(EvidenceView e, KnowledgeBase kb) {
        return kb.find(e.id()).map(rec -> rec.content().equals(e.excerpt()) && rec.title().equals(e.title())).orElse(false);
    }

    /** Case-insensitive whole-word/phrase match. */
    public static boolean contains(String haystack, String term) {
        return Pattern.compile("(?<![\\p{Alnum}])" + Pattern.quote(term) + "(?![\\p{Alnum}])", Pattern.CASE_INSENSITIVE)
                .matcher(haystack).find();
    }

    static List<String> texts(JsonNode array) {
        List<String> out = new ArrayList<>();
        if (array != null) {
            array.forEach(n -> out.add(n.asText()));
        }
        return out;
    }
}
