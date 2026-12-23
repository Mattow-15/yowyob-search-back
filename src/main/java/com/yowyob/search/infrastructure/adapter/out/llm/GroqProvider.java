package com.yowyob.search.infrastructure.adapter.out.llm;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/** Groq : rapide, utilisé en premier. */
@Component
@Order(1)
class GroqProvider implements LlmProvider {

    private static final Logger LOGGER = LoggerFactory.getLogger(GroqProvider.class);

    private final AiProperties properties;
    private final WebClient webClient;

    GroqProvider(AiProperties properties, WebClient.Builder builder) {
        this.properties = properties;
        this.webClient = builder.build();
    }

    @Override
    public Mono<String> generate(String prompt) {
        if (properties.groqApiKey().isBlank()) {
            return Mono.empty();
        }
        Map<String, Object> body = Map.of(
                "model", properties.groqModel(),
                "messages", List.of(Map.of("role", "user", "content", prompt)),
                "temperature", 0.2,
                "max_tokens", 1400);
        return webClient.post()
                .uri("https://api.groq.com/openai/v1/chat/completions")
                .header("Authorization", "Bearer " + properties.groqApiKey())
                .bodyValue(body)
                .retrieve()
                .bodyToMono(ChatCompletion.class)
                .map(ChatCompletion::text)
                .filter(text -> text != null && !text.isBlank())
                .timeout(Duration.ofSeconds(15))
                .onErrorResume(error -> {
                    LOGGER.warn("Groq unavailable ({}); trying Gemini.", error.getClass().getSimpleName());
                    return Mono.empty();
                });
    }
}
