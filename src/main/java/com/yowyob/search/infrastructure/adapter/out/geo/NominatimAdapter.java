package com.yowyob.search.infrastructure.adapter.out.geo;

import com.yowyob.search.application.port.out.AddressGeocoder;
import com.yowyob.search.domain.model.GeocodedAddress;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/** Géocodage par Nominatim (OpenStreetMap). */
@Component
public class NominatimAdapter implements AddressGeocoder {

    private static final Logger LOGGER = LoggerFactory.getLogger(NominatimAdapter.class);

    private final GeoProperties properties;
    private final WebClient webClient;

    public NominatimAdapter(GeoProperties properties, WebClient.Builder builder) {
        this.properties = properties;
        this.webClient = builder.build();
    }

    @Override
    @SuppressWarnings("unchecked")
    public Mono<GeocodedAddress> geocode(String address) {
        return webClient.get()
                .uri(properties.nominatimUrl() + "/search?format=json&limit=1&q={q}", address)
                .header("User-Agent", properties.userAgent())
                .retrieve()
                .bodyToMono(List.class)
                .flatMap(list -> {
                    if (list.isEmpty()) {
                        return Mono.empty();
                    }
                    Map<String, Object> first = (Map<String, Object>) list.get(0);
                    return Mono.just(new GeocodedAddress(
                            String.valueOf(first.get("display_name")),
                            Double.parseDouble(String.valueOf(first.get("lat"))),
                            Double.parseDouble(String.valueOf(first.get("lon")))));
                })
                .onErrorResume(error -> {
                    LOGGER.warn("Géocodage Nominatim indisponible pour '{}': {}", address, error.toString());
                    return Mono.empty();
                });
    }
}
