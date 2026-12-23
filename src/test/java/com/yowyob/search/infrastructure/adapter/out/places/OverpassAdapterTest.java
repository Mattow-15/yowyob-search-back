package com.yowyob.search.infrastructure.adapter.out.places;

import static org.assertj.core.api.Assertions.assertThat;

import com.yowyob.search.domain.model.CrawlArea;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class OverpassAdapterTest {

    @Test
    void formatsCoordinatesWithDotEvenOnFrenchJvm() {
        Locale previous = Locale.getDefault();
        Locale.setDefault(Locale.FRANCE);
        try {
            assertThat(OverpassAdapter.buildQuery("pharmacy", 4.0511, 9.7679, 8000))
                    .contains("around:8000,4.051100,9.767900");
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void skipsRefusingServerAndRetriesOverloadedFallback() {
        List<String> called = new ArrayList<>();
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> {
            called.add(request.url().getHost());
            if (request.url().getHost().equals("principal")) {
                return Mono.just(ClientResponse.create(HttpStatus.NOT_ACCEPTABLE).build());
            }
            if (called.size() == 2) {
                return Mono.just(ClientResponse.create(HttpStatus.GATEWAY_TIMEOUT).build());
            }
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .body("{\"elements\":[{\"id\":7,\"lat\":4.0,\"lon\":9.0,\"tags\":{\"name\":\"P\"}}]}")
                    .build());
        });
        CrawlerProperties properties = new CrawlerProperties(true, "http://principal/api",
                List.of("http://repli/api"), null, null, "t", null, null, null, null);

        StepVerifier.withVirtualTime(() -> new OverpassAdapter(properties, builder)
                        .fetch("pharmacy", new CrawlArea("Douala", 4.0, 9.0, 1000)))
                .thenAwait(Duration.ofMinutes(1))
                .assertNext(place -> assertThat(place).containsEntry("id", "osm_7").containsEntry("city", "Douala"))
                .verifyComplete();
        assertThat(called).containsExactly("principal", "repli", "repli");
    }
}
