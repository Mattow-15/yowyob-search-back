package com.yowyob.search.infrastructure.adapter.out.llm;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/** Google Gemini : utilisé si Groq ne répond pas. */
@Component
@Order(2)
class GeminiProvider implements LlmProvider {

    private static final Logger LOGGER = LoggerFactory.getLogger(GeminiProvider.class);

    private final AiProperties properties;
    private final WebClient webClient;

    GeminiProvider(AiProperties properties, WebClient.Builder builder) {
        this.properties = properties;
        this.webClient = builder.build();
    }

    @Override
    public Mono<String> generate(String prompt) {
        if (properties.geminiApiKey().isBlank()) {
            return Mono.empty();
        }
        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of("temperature", 0.2, "maxOutputTokens", 1400));
        return webClient.post()
                .uri(builder -> builder
                        .scheme("https").host("generativelanguage.googleapis.com")
                        .path("/v1beta/models/{model}:generateContent")
                        .queryParam("key", properties.geminiApiKey())
                        .build(properties.geminiModel()))
                .bodyValue(body)
                .retrieve()
                .bodyToMono(GeminiResponse.class)
                .map(response -> response.candidates() == null || response.candidates().isEmpty()
                        ? "" : response.candidates().getFirst().content().parts().getFirst().text())
                .filter(text -> text != null && !text.isBlank())
                .timeout(Duration.ofSeconds(15))
                .onErrorResume(error -> {
                    LOGGER.warn("Gemini unavailable ({}); trying Ollama.", error.getClass().getSimpleName());
                    return Mono.empty();
                });
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GeminiResponse(List<Candidate> candidates) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Candidate(Content content) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Content(List<Part> parts) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Part(String text) {
    }
}
