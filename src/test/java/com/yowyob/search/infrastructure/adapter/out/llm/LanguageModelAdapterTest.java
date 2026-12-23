package com.yowyob.search.infrastructure.adapter.out.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yowyob.search.domain.model.Faq;
import java.util.List;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class LanguageModelAdapterTest {

    private static final LlmProvider DOWN = prompt -> Mono.empty();
    private static final LlmProvider UP = prompt ->
            Mono.just("Voici : [{\"question\":\"Q ?\",\"answer\":\"R.\"},{\"question\":\"\"}]");
    private static final LlmProvider FORBIDDEN = prompt -> Mono.error(new AssertionError("ne doit pas être appelé"));

    @Test
    void usesNextProviderAndStopsAtFirstAnswer() {
        StepVerifier.create(adapter(true, DOWN, UP, FORBIDDEN).writeFaq("?"))
                .expectNext(List.of(new Faq.Item("Q ?", "R."))).verifyComplete();
    }

    @Test
    void callsNobodyWhenAiIsDisabled() {
        StepVerifier.create(adapter(false, FORBIDDEN).write("?")).verifyComplete();
    }

    private static LanguageModelAdapter adapter(boolean enabled, LlmProvider... providers) {
        AiProperties properties = new AiProperties(enabled, null, null, null, null, null, null);
        return new LanguageModelAdapter(properties, List.of(providers), new ObjectMapper());
    }
}
