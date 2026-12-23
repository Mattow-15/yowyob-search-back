package com.yowyob.search.infrastructure.adapter.out.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yowyob.search.application.port.out.LanguageModel;
import com.yowyob.search.domain.model.Faq;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Essaie les fournisseurs d'IA dans l'ordre jusqu'à la première réponse ; ne fait rien si l'IA est coupée. */
@Component
@EnableConfigurationProperties(AiProperties.class)
public class LanguageModelAdapter implements LanguageModel {

    private final AiProperties properties;
    private final List<LlmProvider> providers;
    private final ObjectMapper objectMapper;

    LanguageModelAdapter(AiProperties properties, List<LlmProvider> providers, ObjectMapper objectMapper) {
        this.properties = properties;
        this.providers = providers;
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<String> write(String prompt) {
        if (!properties.enabled()) {
            return Mono.empty();
        }
        return Flux.fromIterable(providers)
                .concatMap(provider -> provider.generate(prompt), 1)
                .next();
    }

    @Override
    public Mono<List<Faq.Item>> writeFaq(String prompt) {
        return write(prompt).map(this::parseFaq);
    }

    /** Extrait le tableau JSON de la réponse ; liste vide si l'IA n'a pas respecté le format. */
    private List<Faq.Item> parseFaq(String raw) {
        try {
            int start = raw.indexOf('[');
            int end = raw.lastIndexOf(']');
            if (start < 0 || end <= start) return List.of();
            JsonNode root = objectMapper.readTree(raw.substring(start, end + 1));
            List<Faq.Item> items = new ArrayList<>();
            for (JsonNode node : root) {
                String question = node.path("question").asText("").trim();
                String answer = node.path("answer").asText("").trim();
                if (!question.isEmpty() && !answer.isEmpty()) items.add(new Faq.Item(question, answer));
            }
            return items;
        } catch (Exception ignored) {
            return List.of();
        }
    }
}
