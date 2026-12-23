package com.yowyob.search.application.port.out;

import com.yowyob.search.domain.model.DocumentPage;
import com.yowyob.search.domain.model.GeoPoint;
import com.yowyob.search.domain.model.SearchCriteria;
import com.yowyob.search.domain.model.SearchDocument;
import java.util.List;
import java.util.Set;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Lecture des documents dans le moteur de recherche. */
public interface DocumentSearch {

    /** Recherche par mots, par sens et par proximité selon les critères fournis. */
    Flux<SearchDocument> search(SearchCriteria criteria);

    /** Documents d'une collection, sans mot-clé, les plus proches d'abord si {@code center} est fourni. */
    Flux<SearchDocument> browse(String tenantId, String collection, GeoPoint center, int size);

    /** Liste paginée de tous les documents des collections données. */
    Mono<DocumentPage> list(String tenantId, Set<String> collections, int page, int size);

    /** Premier document portant cet identifiant, dans l'ordre des collections données. */
    Mono<SearchDocument> findFirst(String tenantId, List<String> collections, String externalId);
}
