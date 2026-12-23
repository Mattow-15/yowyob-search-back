package com.yowyob.search.application.service;

import com.yowyob.search.application.port.in.AnswerQuestions;
import com.yowyob.search.application.port.in.SearchDocuments;
import com.yowyob.search.application.port.out.LanguageModel;
import com.yowyob.search.domain.model.Answer;
import com.yowyob.search.domain.model.Faq;
import com.yowyob.search.domain.model.SearchDocument;
import com.yowyob.search.domain.model.SearchQuery;
import java.util.List;
import reactor.core.publisher.Mono;

/** Fait rédiger une réponse par l'IA, uniquement à partir des documents trouvés ; repli sans IA. */
public class AnswerService implements AnswerQuestions {

    private static final int ANSWER_SOURCES = 10;
    private static final int FAQ_SOURCES = 8;

    private final SearchDocuments searchDocuments;
    private final LanguageModel languageModel;

    public AnswerService(SearchDocuments searchDocuments, LanguageModel languageModel) {
        this.searchDocuments = searchDocuments;
        this.languageModel = languageModel;
    }

    @Override
    public Mono<Answer> answer(SearchQuery query) {
        return searchDocuments.search(query).take(ANSWER_SOURCES).collectList().flatMap(documents -> {
            if (documents.isEmpty()) {
                return Mono.just(new Answer("Aucun résultat trouvé pour cette recherche.", query.rawQuery(), documents));
            }
            return languageModel.write(buildPrompt(query.rawQuery(), documents))
                    .defaultIfEmpty(fallback(documents))
                    .map(text -> new Answer(text, query.rawQuery(), documents));
        });
    }

    @Override
    public Mono<Faq> faq(SearchQuery query) {
        return searchDocuments.search(query).take(FAQ_SOURCES).collectList().flatMap(documents ->
                languageModel.writeFaq(buildFaqPrompt(query.rawQuery(), documents))
                        .filter(items -> !items.isEmpty())
                        .map(items -> new Faq(items, true))
                        .defaultIfEmpty(new Faq(fallbackFaq(query.rawQuery()), false)));
    }

    private String buildPrompt(String query, List<SearchDocument> documents) {
        StringBuilder context = new StringBuilder();
        for (int i = 0; i < documents.size(); i++) {
            SearchDocument doc = documents.get(i);
            context.append(i + 1).append(". ").append(doc.title());
            append(context, "ville", doc.source().get("city"));
            append(context, "catégorie", doc.source().get("category"));
            append(context, "adresse", doc.source().get("address"));
            append(context, "note", doc.source().get("rating"));
            context.append('\n');
        }
        return """
                Tu es l'assistant de recherche locale YowYob au Cameroun.
                Demande: "%s"
                Résultats réels autorisés:
                %s
                Réponds en français, de façon concise et utile. Utilise uniquement ces résultats.
                N'invente jamais de commerce, adresse, prix ou téléphone. Cite les noms exactement.
                """.formatted(query, context);
    }

    private String buildFaqPrompt(String query, List<SearchDocument> documents) {
        return buildPrompt(query, documents) + """

                Retourne uniquement un tableau JSON de 3 objets au format
                [{"question":"...","answer":"..."}]. Réponses courtes et actionnables.
                """;
    }

    private String fallback(List<SearchDocument> documents) {
        return "Voici les résultats les plus pertinents : " + documents.stream()
                .limit(5).map(SearchDocument::title).reduce((a, b) -> a + ", " + b).orElse("") + ".";
    }

    private List<Faq.Item> fallbackFaq(String query) {
        return List.of(
                new Faq.Item("Comment choisir le bon résultat pour « " + query + " » ?",
                        "Compare la proximité, la note et les informations de chaque fiche."),
                new Faq.Item("Comment contacter un établissement ?",
                        "Utilise le téléphone ou le site affiché sur sa fiche."),
                new Faq.Item("Les résultats sont-ils à jour ?",
                        "Ils proviennent de l'index YowYob alimenté par ses sources officielles et ses crawlers."));
    }

    private void append(StringBuilder target, String label, Object value) {
        if (value != null && !value.toString().isBlank()) target.append(" — ").append(label).append(": ").append(value);
    }
}
