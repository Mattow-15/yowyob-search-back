package com.yowyob.search.application.port.in;

import com.yowyob.search.domain.model.DocumentPage;
import com.yowyob.search.domain.model.SearchDocument;
import com.yowyob.search.domain.model.SearchQuery;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Rechercher et consulter les documents publics. */
public interface SearchDocuments {

    Flux<SearchDocument> search(SearchQuery query);

    /** Titres correspondant à une saisie en cours. */
    Flux<String> suggest(String tenantId, String input, int size);

    Mono<SearchDocument> findByExternalId(String tenantId, String externalId);

    /** Liste paginée des documents publics, sans mot-clé (sitemap). */
    Mono<DocumentPage> list(String tenantId, int page, int size);
}
