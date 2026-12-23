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

/** Ollama : modèle local, dernier recours. */
@Component
@Order(3)
class OllamaProvider implements LlmProvider {

    private static final Logger LOGGER = LoggerFactory.getLogger(OllamaProvider.class);

    private final AiProperties properties;
    private final WebClient webClient;

    OllamaProvider(AiProperties properties, WebClient.Builder builder) {
        this.properties = properties;
        this.webClient = builder.build();
    }

    @Override
    public Mono<String> generate(String prompt) {
        if (properties.ollamaBaseUrl().isBlank() || properties.ollamaModel().isBlank()) {
            return Mono.empty();
        }
        String url = properties.ollamaBaseUrl().replaceAll("/+$", "") + "/v1/chat/completions";
        Map<String, Object> body = Map.of(
                "model", properties.ollamaModel(),
                "messages", List.of(Map.of("role", "user", "content", prompt)),
                "temperature", 0.2,
                "max_tokens", 512,
                "stream", false);
        return webClient.post()
                .uri(url)
                .bodyValue(body)
                .retrieve()
                .bodyToMono(ChatCompletion.class)
                .map(ChatCompletion::text)
                .filter(text -> text != null && !text.isBlank())
                .timeout(Duration.ofSeconds(45))
                .onErrorResume(error -> {
                    LOGGER.warn("Ollama unavailable ({}).", error.getClass().getSimpleName());
                    return Mono.empty();
                });
    }
}
