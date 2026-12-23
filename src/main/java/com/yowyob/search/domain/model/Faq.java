package com.yowyob.search.domain.model;

import java.util.List;

/** Questions/réponses proposées pour une recherche. {@code generated} : rédigées par l'IA ou de repli. */
public record Faq(List<Item> questions, boolean generated) {

    public record Item(String question, String answer) {
    }
}
