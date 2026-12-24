package com.yowyob.search.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.yowyob.search.application.port.out.AddressGeocoder;
import com.yowyob.search.application.port.out.DocumentSearch;
import com.yowyob.search.application.port.out.EmbeddingGenerator;
import com.yowyob.search.application.port.out.IpLocator;
import com.yowyob.search.application.settings.GeoSettings;
import com.yowyob.search.domain.model.GeoPoint;
import com.yowyob.search.domain.model.SearchCriteria;
import com.yowyob.search.domain.model.SearchDocument;
import com.yowyob.search.domain.model.SearchQuery;
import com.yowyob.search.domain.service.DocumentFactory;
import com.yowyob.search.domain.service.KeywordParser;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class SearchServiceTest {

    private final DocumentSearch documentSearch = mock(DocumentSearch.class);
    private final EmbeddingGenerator embeddings = mock(EmbeddingGenerator.class);
    private final GeoSettings settings = new GeoSettings(true, new GeoPoint(4.0511, 9.7679), 10);
    private final SearchService service = new SearchService(documentSearch, embeddings,
            new GeolocationService(mock(AddressGeocoder.class), mock(IpLocator.class), settings),
            new KeywordParser(), settings);
    private final SearchDocument document = DocumentFactory.toDocument("t", "places", "1", Map.of("name", "Trouvé"));

    @BeforeEach
    void setUp() {
        when(embeddings.embed(anyString())).thenReturn(Mono.empty());
        when(documentSearch.search(any())).thenReturn(Flux.just(document));
        when(documentSearch.browse(any(), anyString(), any(), anyInt())).thenReturn(Flux.empty());
    }

    @Test
    void searchesByWordsOnlyWhenEmbeddingsAreUnavailable() {
        SearchCriteria criteria = criteriaFor("comptabilité à Yaoundé");
        // Recherche publique : collections publiques de toutes les entreprises, pas seulement « t ».
        assertThat(criteria.tenantId()).isNull();
        assertThat(criteria.collections()).doesNotContain("user_account", "organization_private", "product_private");
        assertThat(criteria.text()).isEqualTo("comptabilite");
        assertThat(criteria.accentedTerms()).isEqualTo("comptabilité");
        assertThat(criteria.vector()).isNull();
        assertThat(criteria.center()).isEqualTo(new GeoPoint(3.8480, 11.5021));
        assertThat(criteria.radiusKm()).isEqualTo(10);
    }

    @Test
    void addsMeaningWhenEmbeddingsAnswer() {
        when(embeddings.embed("restaurant")).thenReturn(Mono.just(new float[] {1f, 2f}));
        assertThat(criteriaFor("manger").vector()).containsExactly(1f, 2f);
    }

    @Test
    void neverSearchesPrivateCollections() {
        StepVerifier.create(service.search(SearchQuery.of("t", "jean", "user_account", 0, 20))).verifyComplete();
        verifyNoInteractions(documentSearch);
    }

    @Test
    void neverSearchesPrivateVariantsOfPublicCollections() {
        StepVerifier.create(service.search(SearchQuery.of("t", "riz", "product_private", 0, 20))).verifyComplete();
        StepVerifier.create(service.search(SearchQuery.of("t", "sarl", "organization_private", 0, 20)))
                .verifyComplete();
        verifyNoInteractions(documentSearch);
    }

    @Test
    void proposesOrganizationsWhenNothingMatches() {
        when(documentSearch.search(any())).thenReturn(Flux.empty());
        when(documentSearch.browse(isNull(), eq("organization"), any(), eq(20))).thenReturn(Flux.just(document));
        StepVerifier.create(service.search(SearchQuery.of("t", "zzz", null, 0, 20)))
                .expectNext(document).verifyComplete();
    }

    private SearchCriteria criteriaFor(String input) {
        StepVerifier.create(service.search(SearchQuery.of("t", input, null, 0, 20)))
                .expectNext(document).verifyComplete();
        ArgumentCaptor<SearchCriteria> captor = ArgumentCaptor.forClass(SearchCriteria.class);
        verify(documentSearch).search(captor.capture());
        return captor.getValue();
    }
}
