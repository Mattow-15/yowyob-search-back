package com.yowyob.search.infrastructure.adapter.out.embedding;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import org.junit.jupiter.api.Test;

class UnigramTokenizerTest {

    /** Référence produite par la bibliothèque Hugging Face : plusieurs langues, émojis, cas tordus. */
    @Test
    void cutsTextsExactlyLikeHuggingFace() throws Exception {
        UnigramTokenizer tokenizer;
        try (InputStream vocabulary = getClass().getResourceAsStream("/embedding/tokenizer.json")) {
            tokenizer = UnigramTokenizer.load(vocabulary);
        }
        JsonNode cases = new ObjectMapper()
                .readTree(getClass().getResourceAsStream("/embedding/decoupages-reference.json"));
        assertThat(cases.size()).isGreaterThan(50);
        for (JsonNode expected : cases) {
            String text = expected.get("text").asText();
            long[] ids = new ObjectMapper().convertValue(expected.get("ids"), long[].class);
            assertThat(tokenizer.encode(text, 128)).as(text).containsExactly(ids);
        }
    }
}
