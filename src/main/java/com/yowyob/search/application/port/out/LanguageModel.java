package com.yowyob.search.application.port.out;

import com.yowyob.search.domain.model.Faq;
import java.util.List;
import reactor.core.publisher.Mono;

/** Modèle de langage (IA). Le métier ignore le fournisseur utilisé (Groq, Gemini, Ollama…). */
public interface LanguageModel {

    /** Texte rédigé, ou vide si l'IA est désactivée ou indisponible. */
    Mono<String> write(String prompt);

    /** Questions/réponses rédigées, ou vide si l'IA est indisponible ou répond hors format. */
    Mono<List<Faq.Item>> writeFaq(String prompt);
}
