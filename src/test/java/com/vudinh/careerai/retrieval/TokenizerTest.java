package com.vudinh.careerai.retrieval;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TokenizerTest {

    @Test
    void keepsSingleLetterLanguageNames() {
        assertThat(Tokenizer.tokenize("Has he used C or R?")).containsExactly("used", "c", "r");
    }

    @Test
    void dropsPossessiveAndContractionFragments() {
        assertThat(Tokenizer.tokenize("Vu's master's degree, don't")).containsExactly("master", "degree", "don");
    }

    @Test
    void knownLimitationCFamilyCollapsesToOneToken() {
        // Documented limitation: C, C++ and C# are indistinguishable to the lexical index.
        assertThat(Tokenizer.tokenize("C++ C#")).containsExactly("c", "c");
    }
}
