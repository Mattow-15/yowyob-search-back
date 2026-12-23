package com.yowyob.search.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.yowyob.search.application.port.in.IndexDocuments;
import com.yowyob.search.application.port.out.OrganizationBranding;
import com.yowyob.search.domain.service.DocumentFactory;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class OrganizationServicesTest {

    private final IndexDocuments index = mock(IndexDocuments.class);
    private final OrganizationBranding branding = mock(OrganizationBranding.class);
    private final OrganizationEventService events = new OrganizationEventService(branding, index, "t");

    @BeforeEach
    void setUp() {
        when(index.index(anyString(), anyString(), anyString(), anyMap())).thenAnswer(call -> Mono.just(
                DocumentFactory.toDocument(call.getArgument(0), call.getArgument(1), call.getArgument(2),
                        call.getArgument(3))));
        when(index.delete(anyString(), anyString(), anyString())).thenReturn(Mono.empty());
        when(branding.find("t", "o1")).thenReturn(Mono.just(Map.of("name", "Yowyob", "logoUrl", "logo.png")));
    }

    @Test
    void completesEventWithPublicSheetBeforeIndexing() {
        StepVerifier.create(events.handle("CREATED", Map.of("id", "o1", "lat", 4.0, "lng", 9.7))).verifyComplete();
        assertThat(indexed("o1")).containsEntry("name", "Yowyob").containsEntry("logoUrl", "logo.png")
                .containsEntry("latitude", 4.0).containsEntry("longitude", 9.7).containsEntry("source", "KERNEL_ORG");
    }

    @Test
    void deletesOrRejectsWithoutIndexing() {
        StepVerifier.create(events.handle("DELETED", Map.of("organizationId", "o1"))).verifyComplete();
        verify(index).delete("t", "organization", "o1");
        StepVerifier.create(events.handle("CREATED", Map.of("name", "sans id")))
                .verifyError(IllegalArgumentException.class);
        verify(index, never()).index(any(), any(), any(), any());
    }

    @Test
    void syncIgnoresNamelessOrganizationsAndSurvivesFailures() {
        when(index.index(anyString(), anyString(), org.mockito.ArgumentMatchers.eq("ko"), anyMap()))
                .thenReturn(Mono.error(new IllegalStateException("panne")));
        OrganizationSyncService sync = new OrganizationSyncService(() -> Flux.just(
                Map.of("id", "o1", "name", "Yowyob", "address", Map.of("city", "Douala")),
                Map.of("id", "vide"), Map.of("id", "ko", "name", "En panne")), index, "t");
        StepVerifier.create(sync.sync()).expectNext(1L).verifyComplete();
        assertThat(indexed("o1")).containsEntry("city", "Douala");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> indexed(String id) {
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(index).index(org.mockito.ArgumentMatchers.eq("t"), org.mockito.ArgumentMatchers.eq("organization"),
                org.mockito.ArgumentMatchers.eq(id), captor.capture());
        return captor.getValue();
    }
}
