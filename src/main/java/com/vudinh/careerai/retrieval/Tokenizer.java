package com.vudinh.careerai.retrieval;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Lower-case, split on non-alphanumerics, drop stop words, strip a plural "s". Deliberately minimal.
 *
 * <p>Single letters are kept so "C" and "R" stay searchable; only the contraction fragments "s"
 * ("master's") and "t" ("don't") are stop words. Known limitation: "C", "C++" and "C#" all become "c".
 */
final class Tokenizer {

    private static final Set<String> STOP_WORDS = Set.of(
            "s", "t", "a", "an", "and", "are", "as", "at", "be", "by", "can", "did", "do", "does", "for", "from",
            "has", "have", "he", "her", "his", "how", "i", "in", "is", "it", "its", "me", "of", "on",
            "or", "she", "tell", "that", "the", "their", "them", "they", "this", "to", "vu", "dinh",
            "was", "what", "when", "where", "which", "who", "why", "with", "you", "your", "about");

    private Tokenizer() {
    }

    static List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        if (text == null) {
            return tokens;
        }
        for (String raw : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (STOP_WORDS.contains(raw)) {
                continue;
            }
            tokens.add(stem(raw));
        }
        return tokens;
    }

    private static String stem(String token) {
        if (token.length() > 3 && token.endsWith("s") && !token.endsWith("ss")) {
            return token.substring(0, token.length() - 1);
        }
        return token;
    }
}
