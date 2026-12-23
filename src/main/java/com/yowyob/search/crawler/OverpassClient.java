package com.yowyob.search.crawler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;

/**
 * Récupère des points d'intérêt via l'API Overpass (OpenStreetMap), autour d'un centre et d'un rayon.
 * Tolérant aux pannes : en cas d'échec (timeout, 429…), les serveurs de repli sont essayés dans
 * l'ordre ; si tous échouent, renvoie un flux vide.
 */
@Component
@ConditionalOnProperty(prefix = "crawler", name = "enabled", havingValue = "true")
public class OverpassClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(OverpassClient.class);

    private final CrawlerProperties properties;
    private final WebClient webClient;

    public OverpassClient(CrawlerProperties properties, WebClient.Builder builder) {
        this.properties = properties;
        this.webClient = builder
                .codecs(c -> c.defaultCodecs().maxInMemorySize(16 * 1024 * 1024))
                .build();
    }

    /** Récupère les éléments OSM d'un type donné autour d'un point. */
    public Flux<OverpassResponse.Element> fetch(String osmType, double lat, double lng, int radiusMeters) {
        String query = buildQuery(osmType, lat, lng, radiusMeters);
        List<String> urls = Stream.concat(Stream.of(properties.overpassUrl()),
                properties.overpassFallbackUrls().stream()).distinct().toList();
        return Flux.fromIterable(urls)
                .concatMap(url -> request(url, query)
                        .onErrorResume(error -> {
                            LOGGER.warn("Overpass indisponible ({}, type={}): {}", url, osmType, error.toString());
                            return Mono.empty();
                        }), 1)
                .next()
                .flatMapIterable(response -> response.elements() == null ? List.of() : response.elements());
    }

    private Mono<OverpassResponse> request(String url, String query) {
        return webClient.post()
                .uri(url)
                .header("User-Agent", properties.userAgent())
                .accept(MediaType.APPLICATION_JSON)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters.fromFormData("data", query))
                .retrieve()
                .bodyToMono(OverpassResponse.class)
                .timeout(Duration.ofSeconds(40))
                .flatMap(response -> response.failed()
                        ? Mono.error(new IllegalStateException(response.remark()))
                        : Mono.just(response))
                .retryWhen(Retry.backoff(3, Duration.ofSeconds(5))
                        .filter(OverpassClient::isTemporary)
                        .onRetryExhaustedThrow((spec, signal) -> signal.failure()));
    }

    /** Surcharge passagère (429, 5xx, délai) : on insiste. Refus net (406, connexion) : serveur suivant. */
    private static boolean isTemporary(Throwable error) {
        if (error instanceof WebClientResponseException response) {
            return response.getStatusCode().is5xxServerError() || response.getStatusCode().value() == 429;
        }
        return error instanceof TimeoutException || error instanceof IllegalStateException;
    }

    /** Clé OSM appropriée selon le type demandé (shop vs amenity vs tourism). */
    private static String osmKey(String type) {
        return switch (type) {
            case "shop", "supermarket", "market", "mall" -> "shop";
            case "hotel", "guest_house", "hostel", "attraction" -> "tourism";
            default -> "amenity";
        };
    }

    // Locale.ROOT : sous une JVM en français, %f produirait « 4,05 », refusé par Overpass.
    static String buildQuery(String type, double lat, double lng, int radius) {
        String key = osmKey(type);
        return String.format(Locale.ROOT, """
                [out:json][timeout:30];
                (
                  node["%s"="%s"](around:%d,%f,%f);
                  way["%s"="%s"](around:%d,%f,%f);
                  relation["%s"="%s"](around:%d,%f,%f);
                );
                out center tags;
                """,
                key, type, radius, lat, lng,
                key, type, radius, lat, lng,
                key, type, radius, lat, lng);
    }
}
