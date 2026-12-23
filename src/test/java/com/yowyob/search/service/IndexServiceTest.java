package com.yowyob.search.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.yowyob.search.repository.SearchDocRepository;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

class IndexServiceTest {

    @Test
    void emptyBulkCompletesWithoutCallingElasticsearch() {
        SearchDocRepository repository = mock(SearchDocRepository.class);
        IndexService service = new IndexService(repository, mock(EmbeddingClient.class));

        StepVerifier.create(service.indexBulk("t", "places", Flux.empty())).verifyComplete();
        verifyNoInteractions(repository);
    }
}
