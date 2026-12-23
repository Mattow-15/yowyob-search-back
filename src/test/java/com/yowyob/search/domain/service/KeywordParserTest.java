package com.yowyob.search.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class KeywordParserTest {

    private final KeywordParser parser = new KeywordParser();

    @Test
    void keepsAccentedFormOfSearchedWords() {
        KeywordParser.ParsedQuery parsed = parser.parse("Hôpitals près de Yaoundé");
        assertThat(parsed.query()).isEqualTo("hopital");
        assertThat(parsed.accentedTerms()).isEqualTo("hôpital");
        assertThat(parsed.city()).isEqualTo("Yaounde");
    }

    @Test
    void hasNoAccentedTermsForPlainQuery() {
        assertThat(parser.parse("restaurant Douala").accentedTerms()).isEmpty();
    }
}
