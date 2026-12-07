package com.vudinh.careerai.knowledge;

import java.util.List;

/**
 * One retrievable unit of evidence. The {@code id} is stable and is what answers cite.
 * {@code content} is rendered verbatim to users as the supporting excerpt.
 */
public record KnowledgeRecord(
        String id,
        String title,
        String category,
        String content,
        String period,
        List<String> aliases,
        Source source,
        boolean stale,
        String staleNote,
        String conflictGroup,
        String conflictNote) {

    public record Source(
            String sourceId,
            String title,
            String sourceFile,
            String provenance,
            boolean synthetic,
            String lastUpdated) {
    }

    public boolean synthetic() {
        return source.synthetic();
    }

    public boolean inConflictGroup() {
        return conflictGroup != null;
    }
}
