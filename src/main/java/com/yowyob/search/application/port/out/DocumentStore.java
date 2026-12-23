package com.yowyob.search.application.port.out;

import com.yowyob.search.domain.model.SearchDocument;
import java.util.List;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Écriture des documents dans le moteur de recherche. */
public interface DocumentStore {

    Mono<SearchDocument> save(SearchDocument document);

    /** @param documents liste non vide */
    Flux<SearchDocument> saveAll(List<SearchDocument> documents);

    Mono<Void> delete(String tenantId, String collection, String externalId);
}
