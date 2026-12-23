package com.yowyob.search.infrastructure.adapter.in.web;

import com.yowyob.search.application.port.in.CrawlPlaces;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * Déclenchement manuel du crawl : {@code POST /api/crawler/run}. Sous {@code /api/**}, donc soumis
 * à l'auth kernel (réservé à un appelant autorisé). Présent uniquement si {@code crawler.enabled=true}.
 */
@RestController
@RequestMapping("/api/crawler")
@ConditionalOnProperty(prefix = "crawler", name = "enabled", havingValue = "true")
public class CrawlerController {

    private static final Logger LOGGER = LoggerFactory.getLogger(CrawlerController.class);

    private final CrawlPlaces crawlPlaces;

    public CrawlerController(CrawlPlaces crawlPlaces) {
        this.crawlPlaces = crawlPlaces;
    }

    @PostMapping("/run")
    public Mono<ResponseEntity<Map<String, Object>>> run() {
        // Lance le crawl en arrière-plan et répond immédiatement (peut durer plusieurs minutes)
        crawlPlaces.crawl().subscribe(
                count -> { },
                error -> LOGGER.error("Crawl manuel en échec: {}", error.toString()));
        return Mono.just(ResponseEntity.accepted()
                .body(Map.of("status", "started", "message", "Crawl lancé en arrière-plan")));
    }
}
