package com.yowyob.search.infrastructure.adapter.out.elasticsearch;

import com.yowyob.search.application.port.out.DocumentStore;
import com.yowyob.search.domain.model.SearchDocument;
import java.util.List;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class ElasticsearchDocumentStore implements DocumentStore {

    private final SearchDocRepository repository;

    public ElasticsearchDocumentStore(SearchDocRepository repository) {
        this.repository = repository;
    }

    @Override
    public Mono<SearchDocument> save(SearchDocument document) {
        return repository.save(SearchDoc.from(document)).map(SearchDoc::toDocument);
    }

    @Override
    public Flux<SearchDocument> saveAll(List<SearchDocument> documents) {
        // saveAll d'une liste vide ne se termine jamais : le port exige une liste non vide.
        return repository.saveAll(documents.stream().map(SearchDoc::from).toList()).map(SearchDoc::toDocument);
    }

    @Override
    public Mono<Void> delete(String tenantId, String collection, String externalId) {
        return repository.deleteById(SearchDoc.documentId(tenantId, collection, externalId));
    }
}
