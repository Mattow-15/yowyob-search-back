package com.yowyob.search.application.port.in;

import com.yowyob.search.domain.model.SearchDocument;
import java.util.Map;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Ajouter, mettre à jour et supprimer des documents. */
public interface IndexDocuments {

    Mono<SearchDocument> index(String tenantId, String collection, String externalId, Map<String, Object> source);

    /** Chaque élément doit porter un champ {@code id}. */
    Flux<SearchDocument> indexAll(String tenantId, String collection, Flux<Map<String, Object>> sources);

    Mono<Void> delete(String tenantId, String collection, String externalId);
}
