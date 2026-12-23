package com.yowyob.search.infrastructure.adapter.out.geo;

import com.yowyob.search.application.port.out.IpLocator;
import com.yowyob.search.domain.model.IpLocation;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/** Localisation d'une IP par ipapi.co. */
@Component
public class IpApiAdapter implements IpLocator {

    private static final Logger LOGGER = LoggerFactory.getLogger(IpApiAdapter.class);

    private final GeoProperties properties;
    private final WebClient webClient;

    public IpApiAdapter(GeoProperties properties, WebClient.Builder builder) {
        this.properties = properties;
        this.webClient = builder.build();
    }

    @Override
    @SuppressWarnings("unchecked")
    public Mono<IpLocation> locate(String ipAddress) {
        return webClient.get()
                .uri(properties.ipapiUrl() + "/{ip}/json/", ipAddress)
                .header("User-Agent", properties.userAgent())
                .retrieve()
                .bodyToMono(Map.class)
                .map(response -> new IpLocation(
                        parseDouble(response.get("latitude")),
                        parseDouble(response.get("longitude")),
                        (String) response.get("city"),
                        (String) response.get("country_name")))
                .onErrorResume(error -> {
                    LOGGER.warn("Géoloc IP indisponible pour {}: {}", ipAddress, error.toString());
                    return Mono.empty();
                });
    }

    private static Double parseDouble(Object value) {
        return value == null ? null : Double.parseDouble(value.toString());
    }
}
