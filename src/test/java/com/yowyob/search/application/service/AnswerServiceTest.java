package com.yowyob.search.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.yowyob.search.application.port.in.SearchDocuments;
import com.yowyob.search.application.port.out.LanguageModel;
import com.yowyob.search.domain.model.GeoPoint;
import com.yowyob.search.domain.model.SearchDocument;
import com.yowyob.search.domain.model.SearchQuery;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class AnswerServiceTest {

    @Test
    void returnsGeneratedAnswerWithOnlyIndexedSources() {
        SearchDocuments searchService = mock(SearchDocuments.class);
        LanguageModel llmClient = mock(LanguageModel.class);
        SearchDocument document = new SearchDocument("t", "places", "p1", "Pharmacie Centrale",
                "pharmacie douala", Map.of("city", "Douala", "category", "pharmacy"), null,
                new GeoPoint(4.05, 9.76), Instant.now());
        when(searchService.search(any(SearchQuery.class))).thenReturn(Flux.just(document));
        when(llmClient.write(any(String.class))).thenReturn(Mono.just("La Pharmacie Centrale est disponible."));

        AnswerService service = new AnswerService(searchService, llmClient);
        StepVerifier.create(service.answer(SearchQuery.of("t", "pharmacie", null, 0, 10)))
                .assertNext(result -> {
                    assertThat(result.text()).contains("Pharmacie Centrale");
                    assertThat(result.sources()).singleElement().satisfies(source -> {
                        assertThat(source.externalId()).isEqualTo("p1");
                        assertThat(source.source()).containsEntry("city", "Douala");
                    });
                })
                .verifyComplete();
    }

    @Test
    void doesNotCallLlmWhenIndexHasNoResult() {
        SearchDocuments searchService = mock(SearchDocuments.class);
        LanguageModel llmClient = mock(LanguageModel.class);
        when(searchService.search(any(SearchQuery.class))).thenReturn(Flux.empty());

        AnswerService service = new AnswerService(searchService, llmClient);
        StepVerifier.create(service.answer(SearchQuery.of("t", "introuvable", null, 0, 10)))
                .assertNext(result -> assertThat(result.sources()).isEmpty())
                .verifyComplete();
        verifyNoInteractions(llmClient);
    }
}
