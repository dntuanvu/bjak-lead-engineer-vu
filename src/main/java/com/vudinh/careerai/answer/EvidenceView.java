package com.vudinh.careerai.answer;

import com.vudinh.careerai.knowledge.KnowledgeRecord;

import java.util.ArrayList;
import java.util.List;

/** A record as shown to the user: verbatim content plus source, provenance and any stale/ambiguity notes. */
public record EvidenceView(
        String id,
        String title,
        String period,
        String excerpt,
        String source,
        String provenance,
        List<String> notes) {

    static EvidenceView of(KnowledgeRecord r) {
        List<String> notes = new ArrayList<>();
        if (r.stale()) {
            notes.add("Stale: " + r.staleNote());
        }
        if (r.ambiguityNote() != null) {
            notes.add("Ambiguity: " + r.ambiguityNote());
        }
        if (r.conflictNote() != null) {
            notes.add("Conflict: " + r.conflictNote());
        }
        return new EvidenceView(r.id(), r.title(), r.period(), r.content(), r.source().title(),
                r.source().provenance(), List.copyOf(notes));
    }

    String render() {
        StringBuilder sb = new StringBuilder();
        sb.append("[").append(id).append("] ").append(title);
        if (period != null) {
            sb.append(" (").append(period).append(")");
        }
        sb.append("\n").append(excerpt).append("\n");
        notes.forEach(n -> sb.append(n).append("\n"));
        sb.append("Source: ").append(source).append(" [").append(provenance).append("]\n");
        return sb.toString();
    }
}
