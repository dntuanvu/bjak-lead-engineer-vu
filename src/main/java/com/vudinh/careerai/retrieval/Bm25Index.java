package com.vudinh.careerai.retrieval;

import com.vudinh.careerai.knowledge.KnowledgeRecord;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Okapi BM25 over knowledge records, held in memory. The corpus is a few dozen records, so
 * a full scan per query is cheaper and easier to reason about than any external index.
 *
 * <p>Indexed text = title (counted twice as a cheap field boost) + aliases + category + content.
 * Aliases are hand-written per record to bridge recruiter vocabulary ("current role") and CV
 * vocabulary ("Jan 2025 – Present"); that is the documented mitigation for lexical mismatch.
 */
public final class Bm25Index {

    static final double K1 = 1.2;
    static final double B = 0.75;

    private final List<Doc> docs = new ArrayList<>();
    private final Map<String, Integer> documentFrequency = new HashMap<>();
    private final double averageLength;

    private record Doc(KnowledgeRecord record, Map<String, Integer> termFrequency, int length) {
    }

    public record Hit(KnowledgeRecord record, double score) {
    }

    public Bm25Index(List<KnowledgeRecord> records) {
        long totalLength = 0;
        for (KnowledgeRecord r : records) {
            List<String> tokens = new ArrayList<>();
            tokens.addAll(Tokenizer.tokenize(r.title()));
            tokens.addAll(Tokenizer.tokenize(r.title()));
            tokens.addAll(Tokenizer.tokenize(String.join(" ", r.aliases())));
            tokens.addAll(Tokenizer.tokenize(r.category()));
            tokens.addAll(Tokenizer.tokenize(r.content()));
            Map<String, Integer> tf = new HashMap<>();
            tokens.forEach(t -> tf.merge(t, 1, Integer::sum));
            tf.keySet().forEach(t -> documentFrequency.merge(t, 1, Integer::sum));
            docs.add(new Doc(r, tf, tokens.size()));
            totalLength += tokens.size();
        }
        this.averageLength = docs.isEmpty() ? 0 : (double) totalLength / docs.size();
    }

    /** Returns up to {@code k} records with a positive score, best first. Ties break on evidence id for determinism. */
    public List<Hit> search(String query, int k) {
        List<String> queryTerms = Tokenizer.tokenize(query).stream().distinct().toList();
        List<Hit> hits = new ArrayList<>();
        for (Doc doc : docs) {
            double score = 0;
            for (String term : queryTerms) {
                Integer tf = doc.termFrequency().get(term);
                if (tf == null) {
                    continue;
                }
                double idf = idf(term);
                double norm = tf * (K1 + 1) / (tf + K1 * (1 - B + B * doc.length() / averageLength));
                score += idf * norm;
            }
            if (score > 0) {
                hits.add(new Hit(doc.record(), score));
            }
        }
        hits.sort(Comparator.comparingDouble(Hit::score).reversed().thenComparing(h -> h.record().id()));
        return hits.size() > k ? List.copyOf(hits.subList(0, k)) : List.copyOf(hits);
    }

    private double idf(String term) {
        int n = docs.size();
        int df = documentFrequency.getOrDefault(term, 0);
        return Math.log(1 + (n - df + 0.5) / (df + 0.5));
    }
}
