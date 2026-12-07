package com.vudinh.careerai.knowledge;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Loads every {@code *.md} file in the knowledge directory.
 *
 * <pre>
 * ---                      file front matter = source-level metadata
 * source_id: cv-2026-06
 * ...
 * ---
 * ## evidence-id | Title   one section = one record
 * category: experience     record metadata (key: value) until the first blank line
 *
 * Verbatim content ...
 * </pre>
 *
 * Parsing is strict: unknown keys, duplicate ids or empty content fail startup rather than
 * silently producing evidence nobody reviewed.
 */
public final class MarkdownKnowledgeLoader {

    private static final Pattern ID = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");
    private static final Set<String> SOURCE_KEYS =
            Set.of("source_id", "title", "source_file", "provenance", "synthetic", "last_updated", "redactions");
    private static final Set<String> RECORD_KEYS =
            Set.of("category", "period", "aliases", "stale", "stale_note", "conflict_group", "conflict_note",
                    "ambiguity_group", "ambiguity_note");
    /** real = transcribed from a document; candidate-statement = principles stated and approved by the candidate; synthetic = invented. */
    private static final Set<String> PROVENANCE = Set.of("real", "candidate-statement", "synthetic");

    public KnowledgeBase load(Path dir) {
        if (!Files.isDirectory(dir)) {
            throw new KnowledgeFormatException("Knowledge directory not found: " + dir.toAbsolutePath());
        }
        List<KnowledgeRecord> records = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".md")).sorted().toList()) {
                records.addAll(parse(file.getFileName().toString(), Files.readString(file)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (records.isEmpty()) {
            throw new KnowledgeFormatException("No knowledge records found in " + dir.toAbsolutePath());
        }
        return new KnowledgeBase(records);
    }

    List<KnowledgeRecord> parse(String fileName, String text) {
        String normalized = text.replace("\r\n", "\n");
        if (!normalized.startsWith("---\n")) {
            throw error(fileName, "missing front matter");
        }
        int end = normalized.indexOf("\n---\n", 4);
        if (end < 0) {
            throw error(fileName, "unterminated front matter");
        }
        Map<String, String> fm = keyValues(fileName, normalized.substring(4, end).lines().toList(), SOURCE_KEYS);
        String provenance = require(fileName, fm, "provenance");
        if (!PROVENANCE.contains(provenance)) {
            throw error(fileName, "provenance must be one of " + PROVENANCE);
        }
        boolean synthetic = Boolean.parseBoolean(require(fileName, fm, "synthetic"));
        if (synthetic != provenance.equals("synthetic")) {
            throw error(fileName, "synthetic flag and provenance disagree");
        }
        var source = new KnowledgeRecord.Source(
                require(fileName, fm, "source_id"), require(fileName, fm, "title"),
                fm.get("source_file"), provenance, synthetic, fm.get("last_updated"));

        String body = normalized.substring(end + 5);
        String[] sections = ("\n" + body).split("\n## ");
        if (!sections[0].isBlank()) {
            throw error(fileName, "content found before the first '## ' record heading");
        }
        List<KnowledgeRecord> records = new ArrayList<>();
        for (int i = 1; i < sections.length; i++) {
            records.add(parseRecord(fileName, sections[i], source));
        }
        return records;
    }

    private KnowledgeRecord parseRecord(String fileName, String section, KnowledgeRecord.Source source) {
        List<String> lines = section.lines().toList();
        String[] heading = lines.get(0).split("\\|", 2);
        if (heading.length != 2) {
            throw error(fileName, "record heading must be '## id | title': " + lines.get(0));
        }
        String id = heading[0].trim();
        String title = heading[1].trim();
        if (!ID.matcher(id).matches()) {
            throw error(fileName, "invalid evidence id '" + id + "'");
        }
        int i = 1;
        List<String> metaLines = new ArrayList<>();
        while (i < lines.size() && !lines.get(i).isBlank()) {
            metaLines.add(lines.get(i++));
        }
        Map<String, String> meta = keyValues(fileName + "#" + id, metaLines, RECORD_KEYS);
        String content = String.join("\n", lines.subList(i, lines.size())).strip();
        if (content.isEmpty()) {
            throw error(fileName, "record " + id + " has no content");
        }
        if (source.synthetic() && !content.startsWith("SYNTHETIC")) {
            throw error(fileName, "synthetic record " + id + " must start with 'SYNTHETIC' so it is never shown unlabelled");
        }
        String conflictGroup = meta.get("conflict_group");
        if (conflictGroup != null && meta.get("conflict_note") == null) {
            throw error(fileName, "record " + id + " has conflict_group without conflict_note");
        }
        String ambiguityGroup = meta.get("ambiguity_group");
        if (ambiguityGroup != null && meta.get("ambiguity_note") == null) {
            throw error(fileName, "record " + id + " has ambiguity_group without ambiguity_note");
        }
        List<String> aliases = meta.containsKey("aliases")
                ? Arrays.stream(meta.get("aliases").split(",")).map(String::strip).filter(s -> !s.isEmpty()).toList()
                : List.of();
        return new KnowledgeRecord(id, title, require(fileName + "#" + id, meta, "category"), content,
                meta.get("period"), aliases, source, Boolean.parseBoolean(meta.get("stale")),
                meta.get("stale_note"), conflictGroup, meta.get("conflict_note"),
                ambiguityGroup, meta.get("ambiguity_note"));
    }

    private static Map<String, String> keyValues(String where, List<String> lines, Set<String> allowed) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String line : lines) {
            int colon = line.indexOf(':');
            if (colon <= 0) {
                throw error(where, "expected 'key: value' but got: " + line);
            }
            String key = line.substring(0, colon).strip();
            if (!allowed.contains(key)) {
                throw error(where, "unknown key '" + key + "'");
            }
            map.put(key, line.substring(colon + 1).strip());
        }
        return map;
    }

    private static String require(String where, Map<String, String> map, String key) {
        String value = map.get(key);
        if (value == null || value.isBlank()) {
            throw error(where, "missing required key '" + key + "'");
        }
        return value;
    }

    private static KnowledgeFormatException error(String where, String message) {
        return new KnowledgeFormatException(where + ": " + message);
    }
}
