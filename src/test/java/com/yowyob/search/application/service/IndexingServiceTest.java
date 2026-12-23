package com.yowyob.search.application.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.yowyob.search.application.port.out.DocumentStore;
import com.yowyob.search.application.port.out.EmbeddingGenerator;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

class IndexingServiceTest {

    @Test
    void emptyBulkCompletesWithoutCallingTheStore() {
        DocumentStore store = mock(DocumentStore.class);
        IndexingService service = new IndexingService(store, mock(EmbeddingGenerator.class));

        StepVerifier.create(service.indexAll("t", "places", Flux.empty())).verifyComplete();
        verifyNoInteractions(store);
    }
}
