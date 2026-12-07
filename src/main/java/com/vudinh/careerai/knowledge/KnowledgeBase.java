package com.vudinh.careerai.knowledge;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Immutable, in-memory set of knowledge records loaded at startup. */
public final class KnowledgeBase {

    private final Map<String, KnowledgeRecord> byId;

    public KnowledgeBase(List<KnowledgeRecord> records) {
        Map<String, KnowledgeRecord> map = new LinkedHashMap<>();
        for (KnowledgeRecord r : records) {
            if (map.putIfAbsent(r.id(), r) != null) {
                throw new KnowledgeFormatException("Duplicate evidence id: " + r.id());
            }
        }
        this.byId = Collections.unmodifiableMap(map);
    }

    public List<KnowledgeRecord> records() {
        return List.copyOf(byId.values());
    }

    public Optional<KnowledgeRecord> find(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    /** All records sharing a conflict group, so both sides of a conflict can always be shown together. */
    public List<KnowledgeRecord> conflictGroup(String group) {
        return byId.values().stream().filter(r -> group.equals(r.conflictGroup())).toList();
    }

    /** All records sharing an ambiguity group, so both date ranges are always shown together. */
    public List<KnowledgeRecord> ambiguityGroup(String group) {
        return byId.values().stream().filter(r -> group.equals(r.ambiguityGroup())).toList();
    }

    public int size() {
        return byId.size();
    }
}
