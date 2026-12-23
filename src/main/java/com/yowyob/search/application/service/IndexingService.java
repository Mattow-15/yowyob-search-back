package com.yowyob.search.application.service;

import com.yowyob.search.application.port.in.IndexDocuments;
import com.yowyob.search.application.port.out.DocumentStore;
import com.yowyob.search.application.port.out.EmbeddingGenerator;
import com.yowyob.search.domain.model.SearchDocument;
import com.yowyob.search.domain.service.DocumentFactory;
import java.util.Map;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Prépare les documents (titre, texte, position, vecteur) puis les enregistre. */
public class IndexingService implements IndexDocuments {

    /** Un vecteur à la fois par lot : une grosse indexation ne doit pas faire attendre les recherches. */
    private static final int VECTORS_AT_ONCE = 1;

    private final DocumentStore documentStore;
    private final EmbeddingGenerator embeddingGenerator;

    public IndexingService(DocumentStore documentStore, EmbeddingGenerator embeddingGenerator) {
        this.documentStore = documentStore;
        this.embeddingGenerator = embeddingGenerator;
    }

    @Override
    public Mono<SearchDocument> index(String tenantId, String collection, String externalId,
            Map<String, Object> source) {
        return withVector(DocumentFactory.toDocument(tenantId, collection, externalId, source))
                .flatMap(documentStore::save);
    }

    @Override
    public Flux<SearchDocument> indexAll(String tenantId, String collection, Flux<Map<String, Object>> sources) {
        return sources
                .map(source -> {
                    Object id = source.get("id");
                    if (id == null) {
                        throw new IllegalArgumentException("Each bulk item requires an 'id' field.");
                    }
                    return DocumentFactory.toDocument(tenantId, collection, id.toString(), source);
                })
                .flatMapSequential(this::withVector, VECTORS_AT_ONCE)
                .collectList()
                .flatMapMany(documents -> documents.isEmpty() ? Flux.empty() : documentStore.saveAll(documents));
    }

    @Override
    public Mono<Void> delete(String tenantId, String collection, String externalId) {
        return documentStore.delete(tenantId, collection, externalId);
    }

    /** Ajoute le vecteur ; sans vecteur disponible, le document reste trouvable par ses mots. */
    private Mono<SearchDocument> withVector(SearchDocument document) {
        String text = DocumentFactory.embeddingText(document);
        if (text == null) {
            return Mono.just(document);
        }
        return embeddingGenerator.embed(text).map(document::withVector).defaultIfEmpty(document);
    }
}
