package com.yowyob.search.infrastructure.adapter.out.llm;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/** Réponse au format OpenAI « chat completions », partagé par Groq et Ollama. */
@JsonIgnoreProperties(ignoreUnknown = true)
record ChatCompletion(List<Choice> choices) {

    String text() {
        return choices == null || choices.isEmpty() ? "" : choices.getFirst().message().content();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Choice(Message message) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Message(String content) {
    }
}
